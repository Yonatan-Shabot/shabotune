package io.github.yyan115.opentune.data

import android.content.Context
import io.github.yyan115.opentune.core.AudioQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val quality: AudioQuality = AudioQuality.LOSSLESS,
    val mobileQuality: AudioQuality = AudioQuality.LOSSLESS,
    val downloadOnWifi: Boolean = true,
    val offline: Boolean = false,
    /** The id of a theme, or "system". See `appThemes`. */
    val theme: String = io.github.yyan115.opentune.ui.SYSTEM_THEME,
    /** Volume normalization from ReplayGain data: "off", "track" or "album". */
    val normalization: String = "off",
    val equalizer: Boolean = false,
    /** Band levels in millibels, in band order. Empty until the listener changes a band. */
    val equalizerLevels: List<Int> = emptyList(),
    /** The band levels that the listener set by hand, which stay while a preset is chosen. */
    val equalizerCustom: List<Int> = emptyList(),
    /** Whether the Custom entry is the chosen preset. Moving a band chooses it. */
    val equalizerUsesCustom: Boolean = false,
    val bitPerfect: Boolean = false,
    /** Whether music that TIDAL marks as AI-generated may play. While it is off, such a track is greyed out and no queue takes it. */
    val allowAiContent: Boolean = true,
    /** Downloads a track when it is saved with the heart button. At most one of [downloadSaved] and [downloadPlayed] is on. */
    val downloadSaved: Boolean = false,
    /** Downloads each track that counts as played. At most one of [downloadSaved] and [downloadPlayed] is on. */
    val downloadPlayed: Boolean = false,
    val scrobble: Boolean = false,
    val scrobbleServer: String = "https://api.listenbrainz.org",
    /** Whether the first-launch screen was answered. */
    val welcomeDone: Boolean = false,
    /** Keeps playing similar music from TIDAL when the queue ends. */
    val autoplay: Boolean = true,
    /** Tracks played within this many minutes come last in shuffle and are left out of radio and autoplay. Zero turns it off. */
    val avoidRepeatMinutes: Int = 0,
    /** Shows the spectrum of the music over the artwork in the player. */
    val visualizer: Boolean = false,
    /** Looks for a newer release when the app opens. */
    val checkUpdates: Boolean = true,
    /** The permissions page has to be shown, because the listener signed in for the first time and the page was not shown. */
    val setupPending: Boolean = false,
    /** The permissions page was shown once, so it does not come again at the next sign-in. */
    val setupShown: Boolean = false,
    /** The address of the folder that the listener picked for downloads. Empty for the default folder. See [io.github.yyan115.opentune.data.DownloadFolder]. */
    val downloadFolder: String = "",
    /** Shows the album cover of each song in place of its number on the screen of a playlist. Albums keep their numbers. */
    val coversInPlaylists: Boolean = false,
    /** Play and a tap on a song shuffle a playlist. Off plays it in order and turns shuffle off. The Shuffle button always shuffles. See [ShuffleKind]. */
    val shufflePlaylists: Boolean = false,
    /** The same for an album. */
    val shuffleAlbums: Boolean = false,
    /** The same for the top tracks of an artist. */
    val shuffleArtists: Boolean = false,
    /** The same for the saved tracks. */
    val shuffleLiked: Boolean = false,
    /** The same for the files on the device. */
    val shuffleDevice: Boolean = false,
    /**
     * When shuffle turns off after a list started shuffled at a chosen song, the queue goes back to the order of the list and continues after that song.
     * Off, the chosen song stays first and the list follows from its first song.
     */
    val unshuffleInPlace: Boolean = true,
    /** A song that TIDAL will not play, such as one that is not offered in the country, plays from a file of the device with its title, artist and album. */
    val localFallback: Boolean = false,
    /**
     * While offline, a TIDAL song without a download plays from a file of the device with its title, artist and album, and offline lists show such songs.
     * TIDAL cannot be asked offline, so this is any such song, not only one that TIDAL refuses. It works only together with [localFallback].
     */
    val localFallbackOffline: Boolean = false,
) {
    /** Whether the listener's own files stand in for TIDAL songs while offline. The offline switch depends on the main one. */
    val ownFilesOffline: Boolean get() = localFallback && localFallbackOffline

    /** Turns the download of saved tracks on or off. Turning it on turns the download of played tracks off. */
    fun withDownloadSaved(on: Boolean) = copy(downloadSaved = on, downloadPlayed = downloadPlayed && !on)

    /** Turns the download of played tracks on or off. Turning it on turns the download of saved tracks off. */
    fun withDownloadPlayed(on: Boolean) = copy(downloadPlayed = on, downloadSaved = downloadSaved && !on)
}

class AppSettings(context: Context, private val changed: (List<String>) -> Unit = {}) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun quality(key: String, fallback: AudioQuality) = runCatching {
        AudioQuality.valueOf(preferences.getString(key, fallback.name)!!)
    }.getOrDefault(fallback)
    private val mutable = MutableStateFlow(Settings(
        quality = quality("quality", AudioQuality.LOSSLESS), mobileQuality = quality("mobileQuality", AudioQuality.LOSSLESS),
        downloadOnWifi = preferences.getBoolean("downloadOnWifi", true), offline = preferences.getBoolean("offline", false),
        theme = io.github.yyan115.opentune.ui.migrateTheme(preferences.getString("theme", io.github.yyan115.opentune.ui.SYSTEM_THEME) ?: io.github.yyan115.opentune.ui.SYSTEM_THEME, preferences.getString("colorTheme", null)),
        normalization = preferences.getString("normalization", "off") ?: "off", equalizer = preferences.getBoolean("equalizer", false),
        equalizerLevels = preferences.getString("equalizerLevels", "").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() },
        equalizerCustom = preferences.getString("equalizerCustom", "").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() },
        equalizerUsesCustom = preferences.getBoolean("equalizerUsesCustom", false),
        bitPerfect = preferences.getBoolean("bitPerfect", false),
        allowAiContent = preferences.getBoolean("allowAiContent", true),
        // The option that kept saved tracks offline became the download of saved tracks.
        downloadSaved = preferences.getBoolean("downloadSaved", preferences.getBoolean("keepFavoritesOffline", false)),
        downloadPlayed = preferences.getBoolean("downloadPlayed", false),
        scrobble = preferences.getBoolean("scrobble", false), scrobbleServer = preferences.getString("scrobbleServer", "https://api.listenbrainz.org") ?: "https://api.listenbrainz.org",
        welcomeDone = preferences.getBoolean("welcomeDone", false), autoplay = preferences.getBoolean("autoplay", true),
        avoidRepeatMinutes = if (preferences.contains("avoidRepeatMinutes")) preferences.getInt("avoidRepeatMinutes", 0) else io.github.yyan115.opentune.data.RepeatWindow.fromHours(preferences.getInt("avoidRepeatHours", 0)), visualizer = preferences.getBoolean("visualizer", false),
        checkUpdates = preferences.getBoolean("checkUpdates", true), setupPending = preferences.getBoolean("setupPending", false),
        setupShown = preferences.getBoolean("setupShown", false), downloadFolder = preferences.getString("downloadFolder", "").orEmpty(),
        shufflePlaylists = preferences.getBoolean("shufflePlaylists", false), shuffleAlbums = preferences.getBoolean("shuffleAlbums", false),
        shuffleArtists = preferences.getBoolean("shuffleArtists", false), shuffleLiked = preferences.getBoolean("shuffleLiked", false),
        shuffleDevice = preferences.getBoolean("shuffleDevice", false), unshuffleInPlace = preferences.getBoolean("unshuffleInPlace", true),
        coversInPlaylists = preferences.getBoolean("coversInPlaylists", false),
        localFallback = preferences.getBoolean("localFallback", false), localFallbackOffline = preferences.getBoolean("localFallbackOffline", false)).exclusive())
    val state = mutable.asStateFlow()
    fun update(transform: (Settings) -> Settings) {
        val previous = mutable.value
        val next = transform(previous).exclusive()
        val stored = next.stored()
        val editor = preferences.edit().remove("colorTheme").remove("keepFavoritesOffline").remove("avoidRepeatHours")
        stored.forEach { (name, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(name, value)
                is Int -> editor.putInt(name, value)
                else -> editor.putString(name, value as String)
            }
        }
        editor.apply()
        mutable.value = next
        SettingsLog.changes(previous.stored(), stored).takeIf { it.isNotEmpty() }?.let(changed)
    }

    /** Every setting under the name that it is stored by. A setting that is not here is not kept. */
    private fun Settings.stored(): Map<String, Any> = linkedMapOf(
        "quality" to quality.name, "mobileQuality" to mobileQuality.name, "downloadOnWifi" to downloadOnWifi, "offline" to offline, "theme" to theme,
        "normalization" to normalization, "equalizer" to equalizer, "equalizerLevels" to equalizerLevels.joinToString(","),
        "equalizerCustom" to equalizerCustom.joinToString(","), "equalizerUsesCustom" to equalizerUsesCustom, "bitPerfect" to bitPerfect,
        "allowAiContent" to allowAiContent, "downloadSaved" to downloadSaved, "downloadPlayed" to downloadPlayed, "scrobble" to scrobble,
        "scrobbleServer" to scrobbleServer, "welcomeDone" to welcomeDone, "autoplay" to autoplay, "avoidRepeatMinutes" to avoidRepeatMinutes,
        "visualizer" to visualizer, "checkUpdates" to checkUpdates, "setupPending" to setupPending, "setupShown" to setupShown,
        "downloadFolder" to downloadFolder, "coversInPlaylists" to coversInPlaylists, "shufflePlaylists" to shufflePlaylists, "shuffleAlbums" to shuffleAlbums, "shuffleArtists" to shuffleArtists,
        "shuffleLiked" to shuffleLiked, "shuffleDevice" to shuffleDevice, "unshuffleInPlace" to unshuffleInPlace,
        "localFallback" to localFallback, "localFallbackOffline" to localFallbackOffline)
}

/** Settings that arrive from storage or a backup may have both automatic downloads on. The download of saved tracks stays. */
private fun Settings.exclusive() = if (downloadSaved && downloadPlayed) copy(downloadPlayed = false) else this
