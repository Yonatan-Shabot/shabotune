package io.github.yyan115.opentune.core

import java.text.Normalizer
import kotlin.math.abs

/**
 * A file of the listener that plays in place of a TIDAL track that TIDAL will not play, such as a song that is not offered in the country of the account.
 * The listener may own the song and keep a copy of it on the device. The file has its own id, so it is found by its title, artist and album.
 */
object LocalCopy {
    /** The mark at the start of the quality label of a track that plays from a local copy, before the format of the file. */
    const val MARK = "LOCAL"

    private val unavailable = setOf(Problem.TRACK_UNAVAILABLE, Problem.HTTP_NOT_FOUND, Problem.HTTP_FORBIDDEN, Problem.PREVIEW_ONLY)

    /**
     * Whether TIDAL refused the stream of a track for good, so that a local copy may play in its place. A rate limit, a server error, an expired
     * sign-in and a failed connection pass by, and the stream is asked for again instead.
     */
    fun replaces(error: ServiceException): Boolean = error.problem in unavailable

    /** The quality label of a track that plays from a local copy whose own label is [fileQuality], such as "LOCAL · FLAC · 24-bit · 96 kHz". */
    fun label(fileQuality: String?): String = listOfNotNull(MARK, fileQuality?.trim()?.takeIf(String::isNotEmpty)).joinToString(" · ")

    /** Whether a quality label says that the track plays from a local copy. */
    fun isLocalCopy(label: String?): Boolean = label == MARK || label?.startsWith("$MARK · ") == true

    /** The label of the file itself, without the mark of a local copy. Any other label stays as it is. */
    fun fileLabel(label: String): String = if (isLocalCopy(label)) label.removePrefix(MARK).removePrefix(" · ") else label

    /**
     * The file among [files] that is a copy of [track], or null. Its title, artist and album have to match. Of several copies, the one whose length is
     * closest to the track plays, and then the one that was added first. Only files that the listener added are copies, and downloads are not.
     */
    fun find(track: Track, files: List<Track>): Track? = index(files).find(track)

    /** The files of the listener sorted by title and album, so that a long list of tracks can look for copies without comparing each pair. */
    fun index(files: List<Track>): Index = Index(files)

    /** The copies among some files, looked up by the title and the album of a track. See [find]. */
    class Index internal constructor(files: List<Track>) {
        private val byName: Map<String, List<Track>> = files.filter { it.isFile && it.onDevice }.groupBy { key(it) }

        /** Whether there are no files that could be a copy. */
        val isEmpty: Boolean get() = byName.isEmpty()

        /** The copy of [track], as [LocalCopy.find] chooses it, or null. */
        fun find(track: Track): Track? {
            if (name(track.title).isEmpty() || name(track.album).isEmpty()) return null
            return byName[key(track)].orEmpty().asSequence()
                .filter { sameArtist(track.artist, it.artist) }
                .minWithOrNull(compareBy<Track>({ distance(track, it) }, { it.addedAt }, { it.id }))
        }

        private fun key(track: Track) = name(track.title) + "\n" + name(track.album)
    }

    /** Whether [file] has the title, the artist and the album of [track], once case, accents, punctuation and the words of a version are left out. */
    fun matches(track: Track, file: Track): Boolean {
        val title = name(track.title)
        val album = name(track.album)
        if (title.isEmpty() || album.isEmpty()) return false
        return name(file.title) == title && name(file.album) == album && sameArtist(track.artist, file.artist)
    }

    /** The difference in length, with an unknown length as far as can be. */
    private fun distance(track: Track, file: Track): Long =
        if (track.durationMs <= 0 || file.durationMs <= 0) Long.MAX_VALUE else abs(track.durationMs - file.durationMs)

    private val accents = Regex("\\p{M}+")
    private val brackets = Regex("\\([^)]*\\)|\\[[^\\]]*\\]")
    private val featuring = Regex("\\s(feat\\.?|ft\\.?|featuring)\\s.*$")
    private val other = Regex("[^\\p{L}\\p{N}]+")
    private val dash = Regex("\\s[-–—]\\s")
    private val separators = Regex(",|;|&|/|\\s(feat\\.?|ft\\.?|featuring)\\s")

    /** The words that mark a version of a song or an album after a dash, such as "Song - Remastered 2011" or "Album - Single". */
    private val versionWords = setOf("remaster", "remastered", "version", "edit", "mono", "stereo", "single", "explicit", "clean", "deluxe", "edition",
        "bonus", "anniversary", "expanded", "live", "ep")

    private fun plain(text: String): String = accents.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    private fun words(text: String): String = other.replace(text.replace("&", " and "), " ").trim()

    /**
     * A title or an album as it is compared: in lower case, without accents and punctuation, without what is in brackets, a featured artist or the
     * words of a version after a dash. A name that would be left empty keeps what is in brackets.
     */
    fun name(text: String): String {
        val lower = plain(text)
        val parts = dash.split(featuring.replace(brackets.replace(lower, " "), "")).map(String::trim)
        val kept = listOf(parts.first()) + parts.drop(1).filter { part -> words(part).split(' ').none { it in versionWords } }
        return words(kept.joinToString(" ")).ifEmpty { words(lower) }
    }

    /** Whether two artists match: the same name, or a shared artist when there are several, as in "Artist A, Artist B" and "Artist A feat. Artist C". */
    fun sameArtist(first: String, second: String): Boolean {
        val one = words(plain(first))
        if (one.isEmpty()) return false
        if (one == words(plain(second))) return true
        return artists(first).intersect(artists(second)).isNotEmpty()
    }

    private fun artists(text: String): Set<String> =
        separators.split(brackets.replace(plain(text), " ")).map(::words).filter(String::isNotEmpty).toSet()
}
