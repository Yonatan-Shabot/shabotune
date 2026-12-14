package io.github.yyan115.opentune.data

/**
 * The kinds of music that have a setting for automatic shuffle. A list of another kind, such as a mix or the search results, has none,
 * and playing it leaves shuffle as it is.
 */
enum class ShuffleKind {
    /** A playlist of the account or of the device. */
    PLAYLIST,
    ALBUM,
    /** The top tracks of an artist. */
    ARTIST,
    /** The saved tracks. */
    LIKED,
    /** The files on the device. */
    DEVICE;

    companion object {
        /** The kind of the page that a route opens, or null for a page without a setting, such as a mix or Home. */
        fun ofRoute(routeKey: String): ShuffleKind? = when {
            routeKey.startsWith("pages/album") -> ALBUM
            routeKey.startsWith("pages/artist") -> ARTIST
            else -> null
        }
    }
}

/** Whether playing music of this kind shuffles it. */
fun Settings.autoShuffle(kind: ShuffleKind): Boolean = when (kind) {
    ShuffleKind.PLAYLIST -> shufflePlaylists
    ShuffleKind.ALBUM -> shuffleAlbums
    ShuffleKind.ARTIST -> shuffleArtists
    ShuffleKind.LIKED -> shuffleLiked
    ShuffleKind.DEVICE -> shuffleDevice
}

/** The settings with automatic shuffle turned on or off for one kind. */
fun Settings.withAutoShuffle(kind: ShuffleKind, on: Boolean): Settings = when (kind) {
    ShuffleKind.PLAYLIST -> copy(shufflePlaylists = on)
    ShuffleKind.ALBUM -> copy(shuffleAlbums = on)
    ShuffleKind.ARTIST -> copy(shuffleArtists = on)
    ShuffleKind.LIKED -> copy(shuffleLiked = on)
    ShuffleKind.DEVICE -> copy(shuffleDevice = on)
}
