package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.noir.core.database.BookmarkEntity
import com.example.noir.core.database.NoirDatabase
import com.example.noir.core.database.PlaylistEntity
import com.example.noir.core.database.RecycleBinEntity
import com.example.noir.core.security.NoirCryptoManager
import com.example.noir.core.storage.NoirFileEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches exact NOIR brand`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("𝗡Ø𝗜𝗥 🏴", appName)
    }

    @Test
    fun `salted PIN hashing verifies valid and rejects invalid PINs`() {
        val hash = NoirCryptoManager.hashPin("7391")
        assertTrue(NoirCryptoManager.verifyPin("7391", hash))
        assertFalse(NoirCryptoManager.verifyPin("0000", hash))
    }

    @Test
    fun `room database persists playlists, bookmarks, and recycle bin`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NoirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.noirDao()
            dao.insertPlaylist(PlaylistEntity(name = "Dhaka Nights", isSmart = false))
            dao.insertBookmark(BookmarkEntity(mediaType = "VIDEO", title = "Demo Clip", uriOrPath = "file:///demo.mp4", timestampMs = 12000L))
            dao.insertRecycleBinEntry(
                RecycleBinEntity(
                    mediaType = "FILE",
                    title = "temp.txt",
                    originalPath = "/tmp/temp.txt",
                    trashFilePath = "/tmp/trash_temp.txt",
                    mimeType = "text/plain",
                    sizeBytes = 64L,
                    expiresAtMs = System.currentTimeMillis() + 86400000L
                )
            )

            assertEquals(1, dao.observePlaylists().first().size)
            assertEquals("Dhaka Nights", dao.observePlaylists().first().first().name)
            assertEquals(1, dao.observeBookmarks().first().size)
            assertEquals(1, dao.observeRecycleBin().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `file engine creates and extracts zip archives and computes SHA-256`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = NoirFileEngine(context)
        val work = File(context.cacheDir, "zip_test").apply { deleteRecursively(); mkdirs() }
        val sample = File(work, "hello.txt").apply { writeText("NOIR_ARCHIVE_PAYLOAD") }
        val zipFile = File(work, "bundle.zip")
        val extractDir = File(work, "extracted")

        val zipRes = engine.createZipArchive(listOf(sample), zipFile)
        assertTrue(zipRes.isSuccess)
        val entries = engine.inspectZipArchive(zipFile).getOrThrow()
        assertEquals(1, entries.size)
        assertEquals("hello.txt", entries.first().name)

        val extractedCount = engine.extractZipArchive(zipFile, extractDir).getOrThrow()
        assertEquals(1, extractedCount)
        val origSha = engine.computeChecksum(sample.absolutePath, "SHA-256").getOrThrow()
        val extSha = engine.computeChecksum(File(extractDir, "hello.txt").absolutePath, "SHA-256").getOrThrow()
        assertEquals(origSha, extSha)
    }

    @Test
    fun `onboarding transitions to four-tab floating Liquid Glass navigation`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_continue_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_music").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_photos").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_videos").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_files").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("header_hub_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hub_tile_ai_assistant").assertIsDisplayed()
    }
}
