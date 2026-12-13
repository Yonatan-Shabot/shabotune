package io.github.yyan115.opentune

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.yyan115.opentune.core.Track
import io.github.yyan115.opentune.ui.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File

/**
 * A song that TIDAL will not play in the country of the account plays from the listener's own file with its title, artist and album, while the setting
 * is on. The queue keeps the TIDAL song, and the player marks the source as local. Without the setting or without such a file, the song is skipped as before.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class LocalFallbackTest {
    private val fake = FakeTidal()
    private val screen = createAndroidComposeRule<MainActivity>()
    @get:Rule(order = -3) val emptyPlayer = EmptyPlayer()
    @get:Rule(order = -2) val cleanup = LibraryCleanup()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(fake).around(screen)

    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OpenTuneApp
    private val model get() = ViewModelProvider(screen.activity)[MainViewModel::class.java]

    /** A song of the account that TIDAL refuses, and the listener's own file of it, which carries a version in its title as files often do. */
    private val blocked = Track("77001", "Blocked Song", "Some Artist", "Blocked Album", durationMs = 30_000)
    private lateinit var copy: Track
    private lateinit var after: Track

    @Before fun prepare() {
        screen.runOnIdle { model.clearQueue(); model.settings { it.copy(offline = false, welcomeDone = true, theme = "dark", visualizer = false, localFallback = false) } }
        fake.unavailable += blocked.id
        val file = File(app.filesDir, "local-fallback-test.flac")
        InstrumentationRegistry.getInstrumentation().context.assets.open("night-walk.flac").use { input -> file.outputStream().use(input::copyTo) }
        copy = Track("local:fallback-copy", "Blocked Song (Remastered)", "Some Artist", "Blocked Album", durationMs = 30_000,
            localUri = Uri.fromFile(file).toString(), quality = "FLAC · 24-bit · 96 kHz")
        app.library.save(copy)
        screen.waitUntil(10_000) { model.state.value.local.any { it.id == copy.id } }
        after = copy.copy(id = "local:fallback-after", title = "After The Blocked Song")
    }

    @After fun clean() {
        screen.runOnIdle { model.stopPlayback(); model.settings { it.copy(localFallback = false) } }
    }

    private fun streamAsked(id: String) = fake.log.any { it.startsWith("GET tracks/$id/playbackinfopostpaywall") }

    @Test fun theOwnFilePlaysInPlaceOfTheSongAndThePlayerSaysSo() {
        screen.runOnIdle { model.settings { it.copy(localFallback = true) }; model.play(listOf(blocked)) }
        screen.waitUntil(25_000) { model.state.value.playback.playing || model.state.value.playback.error != null }
        assertNull(model.state.value.playback.error)
        assertTrue("The file plays", model.state.value.playback.playing)
        assertTrue("TIDAL was asked first", streamAsked(blocked.id))
        assertEquals("The queue keeps the TIDAL song", listOf(blocked.id), model.state.value.playback.queue.map(Track::id))
        assertEquals("Blocked Song", model.state.value.playback.track?.title)
        assertTrue("The source is marked as local: ${model.state.value.playback.quality}", model.state.value.playback.quality.startsWith("LOCAL · FLAC"))
        screen.onNodeWithTag("mini-player").performClick()
        screen.waitUntil(5_000) { screen.onAllNodesWithText("LOCAL · FLAC").fetchSemanticsNodes().isNotEmpty() }
        screen.onNodeWithText("LOCAL · FLAC").assertExists()
    }

    @Test fun withoutTheSettingTheSongIsSkippedAsBefore() {
        screen.runOnIdle { model.play(listOf(blocked, after)) }
        screen.waitUntil(25_000) { model.state.value.playback.index == 1 && model.state.value.playback.playing }
        assertEquals("After The Blocked Song", model.state.value.playback.track?.title)
        assertTrue("TIDAL was asked", streamAsked(blocked.id))
        assertFalse("No local copy played", app.sources.quality(blocked.id).orEmpty().startsWith("LOCAL"))
    }

    @Test fun withoutAMatchingFileTheSongIsSkipped() {
        val other = blocked.copy(id = "77002", title = "Another Blocked Song")
        fake.unavailable += other.id
        screen.runOnIdle { model.settings { it.copy(localFallback = true) }; model.play(listOf(other, after)) }
        screen.waitUntil(25_000) { model.state.value.playback.index == 1 && model.state.value.playback.playing }
        assertEquals("After The Blocked Song", model.state.value.playback.track?.title)
        assertFalse(app.sources.quality(other.id).orEmpty().startsWith("LOCAL"))
    }

    @Test fun aFileOfAnotherAlbumIsNotACopy() {
        val live = blocked.copy(id = "77003", album = "Blocked Album Live")
        fake.unavailable += live.id
        screen.runOnIdle { model.settings { it.copy(localFallback = true) }; model.play(listOf(live, after)) }
        screen.waitUntil(25_000) { model.state.value.playback.index == 1 && model.state.value.playback.playing }
        assertEquals("After The Blocked Song", model.state.value.playback.track?.title)
        assertFalse(app.sources.quality(live.id).orEmpty().startsWith("LOCAL"))
    }

    @Test fun aQueueOfOneSongWithoutACopyStopsWithTheError() {
        screen.runOnIdle { model.play(listOf(blocked)) }
        screen.waitUntil(25_000) { model.state.value.playback.error != null }
        assertFalse(model.state.value.playback.playing)
    }
}
