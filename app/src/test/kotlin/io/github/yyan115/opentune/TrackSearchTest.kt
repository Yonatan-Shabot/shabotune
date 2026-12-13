package io.github.yyan115.opentune

import io.github.yyan115.opentune.core.Track
import io.github.yyan115.opentune.data.TrackSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackSearchTest {
    private val tracks = listOf(
        Track("1", "Halo", "Beyoncé", "I Am... Sasha Fierce"),
        Track("2", "Love on Top", "Beyoncé", "4"),
        Track("3", "Crazy in Love", "Beyoncé", "Dangerously in Love"),
        Track("4", "Halo", "Walk off the Earth", "Sing It All Away"),
        Track("5", "Café del Mar", "Energy 52", ""),
    )

    private fun ids(query: String) = TrackSearch.filter(tracks, query).map { it.value.id }

    @Test fun anEmptyQueryShowsEveryTrack() {
        assertEquals(listOf("1", "2", "3", "4", "5"), ids(""))
    }

    @Test fun aQueryOfSpacesShowsEveryTrack() {
        assertEquals(listOf("1", "2", "3", "4", "5"), ids("   "))
    }

    @Test fun theCaseOfTheQueryDoesNotMatter() {
        assertEquals(listOf("1", "4"), ids("HALO"))
    }

    @Test fun anAccentInTheTrackIsFoundWithoutTheAccent() {
        assertEquals(listOf("1", "2", "3"), ids("beyonce"))
        assertEquals(listOf("5"), ids("cafe"))
    }

    @Test fun anAccentInTheQueryFindsTheTrackWithoutTheAccent() {
        assertEquals(listOf("5"), ids("café"))
    }

    @Test fun theTitleTheArtistAndTheAlbumAreSearched() {
        assertEquals(listOf("3"), ids("dangerously"))
        assertEquals(listOf("4"), ids("earth"))
        assertEquals(listOf("5"), ids("energy"))
    }

    @Test fun everyWordHasToMatchInAnyOrder() {
        assertEquals(listOf("2", "3"), ids("love beyonce"))
        assertEquals(listOf("2", "3"), ids("beyonce love"))
        assertEquals(listOf("2"), ids("love top"))
    }

    @Test fun extraSpacesBetweenWordsAreIgnored() {
        assertEquals(listOf("2"), ids("  love   top  "))
    }

    @Test fun aQueryThatMatchesNothingShowsNothing() {
        assertTrue(ids("zzz").isEmpty())
        assertTrue(ids("halo zzz").isEmpty())
    }

    @Test fun aTrackWithoutAnAlbumCanStillBeFound() {
        assertEquals(listOf("5"), ids("del mar"))
    }

    @Test fun eachMatchKeepsItsPositionInThePlaylist() {
        val found = TrackSearch.filter(tracks, "halo")
        assertEquals(listOf(0, 3), found.map { it.index })
        assertEquals(listOf("1", "4"), found.map { it.value.id })
    }

    @Test fun theSamePositionStaysWhenTheSameSongIsInThePlaylistTwice() {
        val twice = tracks + tracks[0]
        assertEquals(listOf(0, 3, 5), TrackSearch.filter(twice, "halo").map { it.index })
    }

    @Test fun matchesTestsAWordInTheTrack() {
        assertTrue(TrackSearch.matches(tracks[0], TrackSearch.words("fierce")))
        assertFalse(TrackSearch.matches(tracks[0], TrackSearch.words("fierce love")))
    }

    @Test fun foldRemovesAccentsAndCase() {
        assertEquals("beyonce", TrackSearch.fold("Beyoncé"))
        assertEquals("motley crue", TrackSearch.fold("Mötley Crüe"))
    }
}
