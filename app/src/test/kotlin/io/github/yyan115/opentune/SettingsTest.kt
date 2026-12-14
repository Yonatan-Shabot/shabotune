package io.github.yyan115.opentune

import io.github.yyan115.opentune.data.Settings
import io.github.yyan115.opentune.ui.SYSTEM_THEME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    @Test fun aNewInstallFollowsTheThemeOfTheDevice() {
        assertEquals(SYSTEM_THEME, Settings().theme)
    }

    @Test fun anUnavailableSongIsSkippedUntilTheListenerAllowsTheirOwnFiles() {
        assertFalse(Settings().localFallback)
        assertFalse(Settings().localFallbackOffline)
        assertFalse(Settings().ownFilesOffline)
    }

    @Test fun ownFilesStandInWhileOfflineOnlyWithBothSwitchesOn() {
        assertTrue(Settings(localFallback = true, localFallbackOffline = true).ownFilesOffline)
        assertFalse("The offline switch alone does nothing", Settings(localFallback = false, localFallbackOffline = true).ownFilesOffline)
        assertFalse("The main switch alone leaves offline as it was", Settings(localFallback = true, localFallbackOffline = false).ownFilesOffline)
    }

    @Test fun playlistsKeepTheirNumbersUntilTheCoversAreTurnedOn() {
        assertFalse(Settings().coversInPlaylists)
    }

    @Test fun turningOnTheDownloadOfSavedTracksTurnsOffTheDownloadOfPlayedTracks() {
        val played = Settings().withDownloadPlayed(true)
        assertTrue(played.downloadPlayed); assertFalse(played.downloadSaved)
        val saved = played.withDownloadSaved(true)
        assertTrue(saved.downloadSaved); assertFalse(saved.downloadPlayed)
    }

    @Test fun turningOnTheDownloadOfPlayedTracksTurnsOffTheDownloadOfSavedTracks() {
        val saved = Settings().withDownloadSaved(true)
        val played = saved.withDownloadPlayed(true)
        assertTrue(played.downloadPlayed); assertFalse(played.downloadSaved)
    }

    @Test fun turningAnOptionOffLeavesTheOtherAsItIs() {
        val saved = Settings().withDownloadSaved(true)
        assertEquals(saved, saved.withDownloadPlayed(false))
        assertEquals(Settings(), saved.withDownloadSaved(false))
        val played = Settings().withDownloadPlayed(true)
        assertEquals(Settings(), played.withDownloadPlayed(false))
    }

    @Test fun bothOptionsCanBeOff() {
        val none = Settings().withDownloadSaved(true).withDownloadSaved(false)
        assertFalse(none.downloadSaved); assertFalse(none.downloadPlayed)
    }
}
