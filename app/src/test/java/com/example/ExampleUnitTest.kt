package com.example

import com.example.data.FileMetadataResolver
import com.example.domain.FileCategory
import com.example.domain.OfferedFileItem
import com.example.domain.WireControlMessage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun sanitizeFileName_removesPathTraversalAndUnsafeChars() {
    val sanitized = FileMetadataResolver.sanitizeFileName("../../secret\\photo.jpg")
    assertEquals("____secret_photo.jpg", sanitized)
  }

  @Test
  fun sanitizeFileName_appendsFallbackExtensionWhenMissing() {
    val sanitized = FileMetadataResolver.sanitizeFileName("archive_dump", "zip")
    assertEquals("archive_dump.zip", sanitized)
  }

  @Test
  fun categorize_detectsCommonFileCategories() {
    assertEquals(
      FileCategory.APK,
      FileMetadataResolver.categorize("dropzone.apk", "application/vnd.android.package-archive"),
    )
    assertEquals(
      FileCategory.VIDEO,
      FileMetadataResolver.categorize("clip.mp4", "video/mp4"),
    )
    assertEquals(
      FileCategory.IMAGE,
      FileMetadataResolver.categorize("frame.png", "image/png"),
    )
    assertEquals(
      FileCategory.DOCUMENT,
      FileMetadataResolver.categorize("spec.pdf", "application/pdf"),
    )
  }

  @Test
  fun formattingHelpers_formatBytesSpeedAndEta() {
    assertEquals("0 B", FileMetadataResolver.formatBytes(0))
    assertEquals("1.0 KB", FileMetadataResolver.formatBytes(1024))
    assertEquals("1.0 MB/s", FileMetadataResolver.formatSpeed(1024L * 1024L))
    assertEquals("1m 15s", FileMetadataResolver.formatEta(75L))
    assertEquals("--", FileMetadataResolver.formatEta(null))
  }

  @Test
  fun wireControlMessage_roundTripsJsonSerialization() {
    val json = Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }
    val offer: WireControlMessage =
      WireControlMessage.BatchOffer(
        batchId = "batch-1",
        senderName = "Pixel 9",
        files =
          listOf(
            OfferedFileItem(
              fileId = "f-0",
              fileName = "video.mp4",
              sizeBytes = 104_857_600L,
              mimeType = "video/mp4",
            ),
          ),
      )
    val encoded = json.encodeToString(WireControlMessage.serializer(), offer)
    val decoded = json.decodeFromString(WireControlMessage.serializer(), encoded)
    assertTrue(decoded is WireControlMessage.BatchOffer)
    assertEquals(offer, decoded)
  }
}
