package com.example.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.example.data.FileMetadataResolver
import com.google.android.gms.nearby.connection.Payload
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class SavedFileResult(
  val uriString: String,
  val finalFileName: String,
  val bytesWritten: Long,
)

class FileStorageManager(private val context: Context) {
  companion object {
    private const val BUFFER_SIZE = 64 * 1024 // 64 KB streaming buffer
    private const val MIN_SAFETY_MARGIN_BYTES = 2L * 1024L * 1024L
  }

  suspend fun saveReceivedPayload(
    payload: Payload,
    requestedFileName: String,
    mimeType: String,
    expectedSizeBytes: Long,
    verifyExactSize: Boolean,
  ): Result<SavedFileResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val payloadFile = payload.asFile() ?: error("Incoming payload does not contain a file.")
        val safeName =
          FileMetadataResolver.sanitizeFileName(
            rawName = requestedFileName,
            fallbackExtension = null,
          )
        val storage = FileMetadataResolver.getStorageInfo()
        if (expectedSizeBytes > 0L &&
          storage.availableBytes < expectedSizeBytes + MIN_SAFETY_MARGIN_BYTES
        ) {
          error(
            "Insufficient storage space: need ${FileMetadataResolver.formatBytes(expectedSizeBytes)}, " +
              "available ${FileMetadataResolver.formatBytes(storage.availableBytes)}.",
          )
        }

        val inputStream = openPayloadInputStream(payloadFile)
        val result =
          inputStream.use { source ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              saveToMediaStoreDownloads(
                source = source,
                desiredName = safeName,
                mimeType = mimeType,
                expectedSizeBytes = expectedSizeBytes,
                verifyExactSize = verifyExactSize,
              )
            } else {
              saveToLegacyAppDownloads(
                source = source,
                desiredName = safeName,
                expectedSizeBytes = expectedSizeBytes,
                verifyExactSize = verifyExactSize,
              )
            }
          }

        // Best-effort cleanup of Nearby temporary file once copied & verified
        payloadFile.asUri()?.let { tempUri ->
          runCatching { context.contentResolver.delete(tempUri, null, null) }
        }
        result
      }
    }

  private fun openPayloadInputStream(payloadFile: Payload.File): InputStream {
    payloadFile.asUri()?.let { uri ->
      context.contentResolver.openInputStream(uri)?.let { return it }
    }
    payloadFile.asParcelFileDescriptor()?.let { pfd ->
      return ParcelFileDescriptor.AutoCloseInputStream(pfd)
    }
    @Suppress("DEPRECATION")
    payloadFile.asJavaFile()?.let { javaFile ->
      if (javaFile.exists()) return FileInputStream(javaFile)
    }
    error("Unable to open incoming file payload stream.")
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private suspend fun saveToMediaStoreDownloads(
    source: InputStream,
    desiredName: String,
    mimeType: String,
    expectedSizeBytes: Long,
    verifyExactSize: Boolean,
  ): SavedFileResult {
    val resolver = context.contentResolver
    val uniqueName = resolveUniqueMediaStoreName(desiredName)
    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/DROPZONE"

    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, uniqueName)
        put(
          MediaStore.Downloads.MIME_TYPE,
          mimeType.ifBlank { FileMetadataResolver.guessMimeTypeFromName(uniqueName) },
        )
        put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }

    val targetUri: Uri =
      resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not allocate file in Downloads/DROPZONE.")

    var written = 0L
    try {
      val outStream =
        resolver.openOutputStream(targetUri)
          ?: error("Failed to open output stream for $uniqueName.")
      outStream.use { out ->
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
          coroutineContext.ensureActive()
          val read = source.read(buffer)
          if (read == -1) break
          out.write(buffer, 0, read)
          written += read
        }
        out.flush()
      }

      if (expectedSizeBytes > 0L && verifyExactSize && written != expectedSizeBytes) {
        error("File verification failed: expected $expectedSizeBytes bytes, wrote $written bytes.")
      }

      val completeValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
      resolver.update(targetUri, completeValues, null, null)

      // Verify saved file exists and is readable
      val verifiedSize =
        resolver.openFileDescriptor(targetUri, "r")?.use { pfd -> pfd.statSize } ?: -1L
      if (verifiedSize >= 0L && written > 0L && verifiedSize != written) {
        error("Saved file size mismatch ($verifiedSize vs $written).")
      }

      return SavedFileResult(
        uriString = targetUri.toString(),
        finalFileName = uniqueName,
        bytesWritten = written,
      )
    } catch (t: Throwable) {
      runCatching { resolver.delete(targetUri, null, null) }
      throw t
    }
  }

  private suspend fun saveToLegacyAppDownloads(
    source: InputStream,
    desiredName: String,
    expectedSizeBytes: Long,
    verifyExactSize: Boolean,
  ): SavedFileResult {
    val baseDir =
      context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val dropzoneDir = File(baseDir, "DROPZONE").apply { mkdirs() }
    val targetFile = resolveUniqueLocalFile(dropzoneDir, desiredName)

    var written = 0L
    try {
      FileOutputStream(targetFile).use { out ->
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
          coroutineContext.ensureActive()
          val read = source.read(buffer)
          if (read == -1) break
          out.write(buffer, 0, read)
          written += read
        }
        out.flush()
      }

      if (!targetFile.exists()) {
        error("Saved file does not exist after write.")
      }
      if (expectedSizeBytes > 0L && verifyExactSize && targetFile.length() != expectedSizeBytes) {
        error(
          "File verification failed: expected $expectedSizeBytes bytes, saved ${targetFile.length()} bytes.",
        )
      }

      val providerUri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)

      return SavedFileResult(
        uriString = providerUri.toString(),
        finalFileName = targetFile.name,
        bytesWritten = written,
      )
    } catch (t: Throwable) {
      runCatching { targetFile.delete() }
      throw t
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun resolveUniqueMediaStoreName(desiredName: String): String {
    val existingNames = HashSet<String>()
    val projection = arrayOf(MediaStore.Downloads.DISPLAY_NAME)
    val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
    val selectionArgs = arrayOf("%DROPZONE%")

    runCatching {
      context.contentResolver
        .query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, selectionArgs, null)
        ?.use { cursor ->
          val idx = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
          if (idx >= 0) {
            while (cursor.moveToNext()) {
              cursor.getString(idx)?.let { existingNames.add(it) }
            }
          }
        }
    }

    if (desiredName !in existingNames) return desiredName
    val (base, ext) = splitNameAndExtension(desiredName)
    var index = 1
    while (index < 10_000) {
      val candidate = if (ext.isEmpty()) "$base ($index)" else "$base ($index).$ext"
      if (candidate !in existingNames) return candidate
      index++
    }
    return "${base}_${System.currentTimeMillis()}" + if (ext.isEmpty()) "" else ".$ext"
  }

  private fun resolveUniqueLocalFile(dir: File, desiredName: String): File {
    val initial = File(dir, desiredName)
    if (!initial.exists()) return initial
    val (base, ext) = splitNameAndExtension(desiredName)
    var index = 1
    while (index < 10_000) {
      val candidateName = if (ext.isEmpty()) "$base ($index)" else "$base ($index).$ext"
      val candidate = File(dir, candidateName)
      if (!candidate.exists()) return candidate
      index++
    }
    return File(dir, "${base}_${System.currentTimeMillis()}" + if (ext.isEmpty()) "" else ".$ext")
  }

  private fun splitNameAndExtension(name: String): Pair<String, String> {
    val dot = name.lastIndexOf('.')
    return if (dot > 0 && dot < name.length - 1) {
      name.substring(0, dot) to name.substring(dot + 1)
    } else {
      name to ""
    }
  }
}
