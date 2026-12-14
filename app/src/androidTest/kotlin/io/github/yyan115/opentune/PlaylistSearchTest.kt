package io.github.yyan115.opentune

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yyan115.opentune.core.Release
import io.github.yyan115.opentune.core.ReleaseType
import io.github.yyan115.opentune.core.Track
import io.github.yyan115.opentune.ui.AppState
import io.github.yyan115.opentune.ui.DetailScreen
import io.github.yyan115.opentune.ui.MainViewModel
import io.github.yyan115.opentune.ui.OpenTuneTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The search field of a playlist narrows its songs. A song that is found keeps its place in the playlist, and the order of the playlist is not changed from the matches. */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class PlaylistSearchTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val menus = mutableListOf<Triple<String, Int, Boolean>>()

    private val songs = listOf(
        Track("tidal-1", "Alpha", "Beyoncé", "First"),
        Track("tidal-2", "Bravo", "Someone", "Second"),
        Track("tidal-3", "Charlie", "Beyoncé", "Third"),
        Track("tidal-4", "Delta", "Other", "Fourth"),
    )

    private fun show(tracks: List<Track> = songs) {
        val model = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val release = Release("tidal-playlist", "Pop hits", "TIDAL", null, type = ReleaseType.PLAYLIST)
        val state = mutableStateOf(AppState(detail = release, detailTracks = tracks))
        compose.setContent { OpenTuneTheme("dark") { DetailScreen(state.value, model, onMenu = { track, position, canMove -> menus += Triple(track.title, position, canMove) }) } }
        compose.waitForIdle()
    }

    private fun search(query: String) {
        compose.onNodeWithTag("playlist-search").performTextInput(query)
        compose.waitForIdle()
    }

    private fun scrollTo(title: String) = compose.onNodeWithTag("detail-list").performScrollToNode(hasText(title))

    @Test fun theFieldIsAboveTheSongs() {
        show()
        scrollTo("Alpha")
        compose.onNodeWithTag("playlist-search").assertExists()
        compose.onNodeWithTag("playlist-search-empty").assertDoesNotExist()
    }

    @Test fun aPlaylistWithoutSongsHasNoField() {
        show(emptyList())
        compose.onNodeWithTag("playlist-search").assertDoesNotExist()
    }

    @Test fun typingNarrowsTheSongsToTheMatches() {
        show()
        search("charlie")
        scrollTo("Charlie")
        compose.onNodeWithText("Charlie").assertExists()
        compose.onNodeWithText("Alpha").assertDoesNotExist()
        compose.onNodeWithText("Bravo").assertDoesNotExist()
        compose.onNodeWithText("Delta").assertDoesNotExist()
    }

    @Test fun theArtistIsSearchedAndAccentsAreIgnored() {
        show()
        search("beyonce")
        scrollTo("Alpha")
        compose.onNodeWithText("Alpha").assertExists()
        compose.onNodeWithText("Charlie").assertExists()
        compose.onNodeWithText("Bravo").assertDoesNotExist()
    }

    @Test fun aQueryWithoutAMatchShowsAMessage() {
        show()
        search("zzz")
        compose.onNodeWithTag("detail-list").performScrollToNode(hasTestTag("playlist-search-empty"))
        compose.onNodeWithText("No songs match").assertExists()
        compose.onNodeWithText("Alpha").assertDoesNotExist()
    }

    @Test fun clearingTheQueryBringsBackEverySong() {
        show()
        search("zzz")
        compose.onNodeWithContentDescription("Clear filter").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("playlist-search-empty").assertDoesNotExist()
        scrollTo("Delta")
        compose.onNodeWithText("Alpha").assertExists()
        compose.onNodeWithText("Delta").assertExists()
    }

    @Test fun aSongThatIsFoundKeepsItsPlaceInThePlaylist() {
        show()
        search("delta")
        scrollTo("Delta")
        compose.onNodeWithContentDescription("Options for Delta").performClick()
        assertEquals("The fourth song is at position 3, though it is the only song shown", listOf(Triple("Delta", 3, false)), menus)
    }

    @Test fun aSongMayMoveOnlyWhenNoSearchHidesSongs() {
        show()
        scrollTo("Bravo")
        compose.onNodeWithContentDescription("Options for Bravo").performClick()
        assertEquals(Triple("Bravo", 1, true), menus.single())
        menus.clear()
        search("bravo")
        scrollTo("Bravo")
        compose.onNodeWithContentDescription("Options for Bravo").performClick()
        assertEquals(Triple("Bravo", 1, false), menus.single())
        assertTrue(menus.all { it.second == 1 })
    }

    @Test fun aQueryOfSpacesHidesNothing() {
        show()
        search("   ")
        scrollTo("Delta")
        compose.onNodeWithText("Alpha").assertExists()
        compose.onNodeWithTag("playlist-search-empty").assertDoesNotExist()
        compose.onNodeWithContentDescription("Options for Delta").performClick()
        assertEquals("A query of spaces does not count as a search", Triple("Delta", 3, true), menus.single())
    }
}
