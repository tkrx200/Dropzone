package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.domain.FileCategory
import com.example.domain.SelectedFile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceStorageInfo(
  val totalBytes: Long,
  val availableBytes: Long,
) {
  val usedBytes: Long
    get() = (totalBytes - availableBytes).coerceAtLeast(0L)

  val usedFraction: Float
    get() =
      if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object FileMetadataResolver {
  suspend fun resolveSelectedFile(context: Context, uri: Uri): SelectedFile? =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      var rawName: String? = null
      var sizeBytes = -1L

      runCatching {
        resolver.query(
          uri,
          arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
          null,
          null,
          null,
        )?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0) rawName = cursor.getString(nameIdx)
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
          }
        }
      }

      if (sizeBytes <= 0L) {
        runCatching {
          resolver.openFileDescriptor(uri, "r")?.use { pfd ->
            if (pfd.statSize > 0L) sizeBytes = pfd.statSize
          }
        }
      }

      val mimeType =
        resolver.getType(uri)?.takeIf { it.isNotBlank() }
          ?: guessMimeTypeFromName(rawName.orEmpty())

      val fallbackExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
      val fileName =
        sanitizeFileName(
          rawName = rawName ?: "file_${System.currentTimeMillis()}",
          fallbackExtension = fallbackExt,
        )

      if (sizeBytes < 0L) sizeBytes = 0L

      SelectedFile(
        uriString = uri.toString(),
        fileName = fileName,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        category = categorize(fileName, mimeType),
      )
    }

  fun sanitizeFileName(rawName: String, fallbackExtension: String? = null): String {
    val cleaned =
      rawName
        .replace('\\', '_')
        .replace('/', '_')
        .replace("\u0000", "")
        .replace("..", "_")
        .trim()
        .trimStart('.')
        .ifBlank { "dropzone_file" }

    val safe =
      if (cleaned.length > 180) {
        val dot = cleaned.lastIndexOf('.')
        if (dot > 0 && cleaned.length - dot <= 12) {
          val ext = cleaned.substring(dot)
          cleaned.take(180 - ext.length) + ext
        } else {
          cleaned.take(180)
        }
      } else {
        cleaned
      }

    return if (!safe.contains('.') && !fallbackExtension.isNullOrBlank()) {
      "$safe.$fallbackExtension"
    } else {
      safe
    }
  }

  fun guessMimeTypeFromName(fileName: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    if (ext == "apk") return "application/vnd.android.package-archive"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
  }

  fun categorize(fileName: String, mimeType: String): FileCategory {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    val mime = mimeType.lowercase(Locale.US)
    return when {
      ext == "apk" || mime == "application/vnd.android.package-archive" -> FileCategory.APK
      mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "dng") ->
        FileCategory.IMAGE
      mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp") ->
        FileCategory.VIDEO
      mime.startsWith("audio/") || ext in setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus") ->
        FileCategory.AUDIO
      ext in setOf("zip", "tar", "gz", "7z", "rar", "bz2") ||
        mime in setOf("application/zip", "application/x-tar", "application/gzip") ->
        FileCategory.ARCHIVE
      mime.startsWith("text/") ||
        mime == "application/pdf" ||
        ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "json") ->
        FileCategory.DOCUMENT
      else -> FileCategory.OTHER
    }
  }

  fun getStorageInfo(): DeviceStorageInfo {
    return runCatching {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        DeviceStorageInfo(
          totalBytes = stat.totalBytes,
          availableBytes = stat.availableBytes,
        )
      }
      .getOrDefault(DeviceStorageInfo(totalBytes = 0L, availableBytes = 0L))
  }

  fun openFileWithIntent(context: Context, uriString: String, mimeType: String): Result<Unit> {
    return runCatching {
      val parsedUri = Uri.parse(uriString)
      val contentUri =
        if (parsedUri.scheme.equals("file", ignoreCase = true)) {
          val file = File(requireNotNull(parsedUri.path) { "Invalid file URI" })
          if (!file.exists()) {
            error("File no longer exists at saved location.")
          }
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
          // Verify content URI is still readable
          context.contentResolver.openAssetFileDescriptor(parsedUri, "r")?.close()
          parsedUri
        }

      val resolvedMime = mimeType.ifBlank { "*/*" }
      val viewIntent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(contentUri, resolvedMime)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

      if (viewIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(viewIntent)
      } else {
        val fallbackIntent =
          Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        val chooser =
          Intent.createChooser(fallbackIntent, "Open file with").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        context.startActivity(chooser)
      }
    }
  }

  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
      String.format(Locale.US, "%d B", bytes)
    } else {
      String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
  }

  fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "-- MB/s"
    return "${formatBytes(bytesPerSec)}/s"
  }

  fun formatEta(etaSeconds: Long?): String {
    if (etaSeconds == null || etaSeconds < 0L) return "--"
    val mins = etaSeconds / 60
    val secs = etaSeconds % 60
    return when {
      mins >= 60 -> {
        val hrs = mins / 60
        val remMins = mins % 60
        "${hrs}h ${remMins}m"
      }
      mins > 0 -> "${mins}m ${secs}s"
      else -> "${secs}s"
    }
  }

  fun formatTimestamp(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
  }
}
