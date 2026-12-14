package io.github.yyan115.opentune

import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.yyan115.opentune.core.Track
import io.github.yyan115.opentune.data.ShuffleKind
import io.github.yyan115.opentune.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Play and a tap on a song follow the setting of the kind of list. A kind that is on shuffles, a kind that is off plays in order and turns shuffle off,
 * and a list without a kind leaves shuffle as it is.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class AutoShuffleTest {
    @get:Rule(order = -3) val emptyPlayer = EmptyPlayer()
    @get:Rule(order = -2) val cleanup = LibraryCleanup()
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var app: OpenTuneApp
    private lateinit var model: MainViewModel
    private lateinit var songs: List<Track>

    @Before fun seedTracks() {
        app = compose.activity.application as OpenTuneApp
        model = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        compose.runOnIdle { model.clearQueue(); model.settings { it.copy(theme = "light", offline = false, welcomeDone = true, visualizer = false) } }
        val file = File(app.filesDir, "auto-shuffle-test.flac")
        InstrumentationRegistry.getInstrumentation().context.assets.open("night-walk.flac").use { input -> file.outputStream().use(input::copyTo) }
        val first = Track("local:auto-shuffle-1", "Song 1", "Artist", "Album", durationMs = 30_000, localUri = Uri.fromFile(file).toString(), quality = "FLAC · 24-bit · 96 kHz")
        app.library.save(first)
        compose.waitUntil(10_000) { model.state.value.local.any { it.id == first.id } }
        songs = (1..12).map { first.copy(id = "local:auto-shuffle-$it", title = "Song $it") }
        // The player keeps the shuffle setting between tests, so every test starts with every kind off and shuffle off.
        compose.runOnIdle { model.settings { it.copy(shufflePlaylists = false, shuffleAlbums = false, shuffleArtists = false, shuffleLiked = false, shuffleDevice = false, unshuffleInPlace = true) } }
        setShuffle(false)
    }

    private fun setShuffle(on: Boolean) {
        compose.runOnIdle { model.play(songs.take(1), 0, "", shuffle = on) }
        compose.waitUntil(10_000) { model.state.value.playback.shuffle == on }
    }

    private fun ids() = model.state.value.playback.queue.map(Track::id)

    private fun shuffleOn() = model.state.value.playback.shuffle

    private fun settingOn(kind: ShuffleKind) = compose.runOnIdle {
        model.settings { s -> when (kind) {
            ShuffleKind.PLAYLIST -> s.copy(shufflePlaylists = true)
            ShuffleKind.ALBUM -> s.copy(shuffleAlbums = true)
            ShuffleKind.ARTIST -> s.copy(shuffleArtists = true)
            ShuffleKind.LIKED -> s.copy(shuffleLiked = true)
            ShuffleKind.DEVICE -> s.copy(shuffleDevice = true)
        } }
    }

    @Test fun aTapOnASongOfAKindThatIsOnStartsThere_andShufflesTheRest() {
        ShuffleKind.entries.forEach { kind ->
            setShuffle(false)
            settingOn(kind)
            compose.runOnIdle { model.playFrom(songs, 4, kind) }
            compose.waitUntil(10_000) { shuffleOn() && ids().size == songs.size }
            assertEquals("$kind: the song that was tapped plays first", songs[4].id, ids().first())
            assertEquals("$kind: no song is lost", songs.map(Track::id).toSet(), ids().toSet())
        }
    }

    @Test fun aTapOnASongOfAKindThatIsOffPlaysInOrderAndTurnsShuffleOff() {
        ShuffleKind.entries.forEach { kind ->
            setShuffle(true)
            compose.runOnIdle { model.playFrom(songs, 3, kind) }
            compose.waitUntil(10_000) { !shuffleOn() && ids().size == songs.size }
            assertEquals("$kind: the songs are in the order of the list", songs.map(Track::id), ids())
        }
    }

    @Test fun thePlayButtonOfAKindThatIsOnShufflesTheWholeList() {
        settingOn(ShuffleKind.PLAYLIST)
        compose.runOnIdle { model.playCollection(songs, ShuffleKind.PLAYLIST) }
        compose.waitUntil(10_000) { shuffleOn() && ids().size == songs.size }
        assertEquals("No song is lost", songs.map(Track::id).toSet(), ids().toSet())
    }

    @Test fun thePlayButtonOfAKindThatIsOffPlaysFromTheFirstSongAndTurnsShuffleOff() {
        setShuffle(true)
        compose.runOnIdle { model.playCollection(songs, ShuffleKind.ALBUM) }
        compose.waitUntil(10_000) { !shuffleOn() && ids().size == songs.size }
        assertEquals(songs.map(Track::id), ids())
    }

    @Test fun aKindThatIsOnDoesNotChangeAnotherKind() {
        settingOn(ShuffleKind.PLAYLIST)
        compose.runOnIdle { model.playFrom(songs, 0, ShuffleKind.ALBUM) }
        compose.waitUntil(10_000) { ids().size == songs.size }
        assertFalse("Albums are off, so they play in order", shuffleOn())
        assertEquals(songs.map(Track::id), ids())
    }

    @Test fun aListWithoutAKindLeavesShuffleAsItIs() {
        settingOn(ShuffleKind.PLAYLIST)
        setShuffle(true)
        compose.runOnIdle { model.playFrom(songs, 0, null) }
        compose.waitUntil(10_000) { ids().size == songs.size }
        assertTrue("A list without a kind keeps shuffle on", shuffleOn())
        setShuffle(false)
        compose.runOnIdle { model.playFrom(songs, 0, null) }
        compose.waitUntil(10_000) { ids().size == songs.size }
        assertFalse("and keeps it off", shuffleOn())
    }

    @Test fun theShuffleOfThePlayerStillWorksWhileAKindIsOff() {
        compose.runOnIdle { model.playFrom(songs, 0, ShuffleKind.ALBUM) }
        compose.waitUntil(10_000) { ids().size == songs.size }
        compose.runOnIdle { model.toggleShuffle() }
        compose.waitUntil(10_000) { shuffleOn() && ids() != songs.map(Track::id) }
        assertEquals("The song that plays stays first", songs.first().id, ids().first())
        assertEquals("No song is lost", songs.map(Track::id).toSet(), ids().toSet())
    }

    @Test fun turningShuffleOffAfterATapContinuesAfterThatSongInTheList() {
        settingOn(ShuffleKind.PLAYLIST)
        compose.runOnIdle { model.playFrom(songs, 4, ShuffleKind.PLAYLIST) }
        val tapped = songs.map(Track::id).let { it.filterIndexed { place, _ -> place != 4 } }
        compose.waitUntil(10_000) { shuffleOn() && ids().size == songs.size && ids().drop(1) != tapped }
        compose.runOnIdle { model.toggleShuffle() }
        compose.waitUntil(10_000) { !shuffleOn() && ids() == songs.map(Track::id) }
        assertEquals("The song that plays stays where it is in the list, so the next one is the song after it", songs[4].id, ids()[4])
        assertEquals("The song after it in the list is next", songs[5].id, ids()[5])
    }
}
