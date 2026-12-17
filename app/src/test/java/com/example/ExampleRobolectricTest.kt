package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.DropzoneDatabase
import com.example.database.TransferHistoryEntity
import com.example.domain.TransferDirection
import com.example.domain.TransferStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
  @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun appLaunches_andNavigatesBetweenPrimaryScreens() {
    composeRule.waitForIdle()
    composeRule.onNodeWithText("DROPZONE").assertIsDisplayed()

    // Navigate to SEND
    composeRule.onNodeWithTag("home_send_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("send_pick_files_button").assertExists()

    // Navigate to RECEIVE via bottom bar
    composeRule.onNodeWithTag("nav_receive").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("receive_toggle_advertising_button").assertExists()

    // Navigate to TRANSFERS, HISTORY, SETTINGS
    composeRule.onNodeWithTag("nav_transfers").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("ACTIVE TRANSFERS").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_history").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("HISTORY").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("settings_device_name_input").assertIsDisplayed()
  }

  @Test
  fun roomHistoryDatabase_persistsAndQueriesRecords() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, DropzoneDatabase::class.java).allowMainThreadQueries().build()
    try {
      val dao = db.transferHistoryDao()
      dao.insert(
        TransferHistoryEntity(
          transferId = "tx-100",
          fileName = "demo.mp4",
          sizeBytes = 2_048_000L,
          mimeType = "video/mp4",
          direction = TransferDirection.RECEIVE.name,
          status = TransferStatus.COMPLETED.name,
          peerName = "Pixel 8",
          timestampMillis = 1_700_000_000_000L,
          savedUriString = "content://downloads/demo.mp4",
        ),
      )
      val items = dao.observeAll().first()
      assertEquals(1, items.size)
      assertEquals("demo.mp4", items.first().fileName)
      assertEquals(TransferStatus.COMPLETED.name, items.first().status)
    } finally {
      db.close()
    }
  }
}
