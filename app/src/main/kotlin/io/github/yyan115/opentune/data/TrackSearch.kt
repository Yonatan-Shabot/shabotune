package io.github.yyan115.opentune.data

import io.github.yyan115.opentune.core.Track
import java.text.Normalizer

/** The search in the songs of one playlist. It runs on the songs that are already loaded, because TIDAL has no search inside a playlist. */
object TrackSearch {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")

    /** The text in lower case and without accents, so that "beyonce" is found in "Beyoncé". */
    fun fold(text: String): String = marks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    /** The words of a query. A query of spaces only has none. */
    fun words(query: String): List<String> = fold(query).split(spaces).filter { it.isNotEmpty() }

    /** Whether every word is in the title, the artist or the album of the track, in any order. A query without words matches every track. */
    fun matches(track: Track, words: List<String>): Boolean {
        if (words.isEmpty()) return true
        val text = fold("${track.title} ${track.artist} ${track.album}")
        return words.all { it in text }
    }

    /** The tracks that match, each with its position in [tracks]. The position stays what play, the menu and the edits of the playlist use. */
    fun filter(tracks: List<Track>, query: String): List<IndexedValue<Track>> {
        val words = words(query)
        return tracks.withIndex().filter { matches(it.value, words) }
    }
}
