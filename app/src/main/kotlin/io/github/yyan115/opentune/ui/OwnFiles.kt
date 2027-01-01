package io.github.yyan115.opentune.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.yyan115.opentune.core.LocalCopy
import io.github.yyan115.opentune.core.Track

/**
 * The listener's own files that stand in for TIDAL songs while offline, or null while they do not. An offline list keeps a song without a download
 * when one of these files has its title, artist and album, because the file plays in its place. The index is built once for each change of the files.
 */
@Composable
fun rememberOfflineCopies(state: AppState): LocalCopy.Index? {
    val on = state.settings.offline && state.settings.ownFilesOffline
    return remember(state.local, on) { if (on) LocalCopy.index(state.local) else null }
}

/** Whether [track] has a file of the listener that plays in its place while offline. */
fun LocalCopy.Index?.covers(track: Track): Boolean = this != null && find(track) != null
