package io.github.yyan115.opentune

import io.github.yyan115.opentune.data.Settings
import io.github.yyan115.opentune.data.ShuffleKind
import io.github.yyan115.opentune.data.autoShuffle
import io.github.yyan115.opentune.data.withAutoShuffle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShuffleKindTest {
    @Test fun noKindShufflesUntilTheListenerTurnsItOn() {
        ShuffleKind.entries.forEach { assertFalse("$it", Settings().autoShuffle(it)) }
    }

    @Test fun turningShuffleOffContinuesInPlaceUntilTheListenerChoosesOtherwise() {
        assertTrue(Settings().unshuffleInPlace)
        assertFalse(Settings().copy(unshuffleInPlace = false).unshuffleInPlace)
    }

    @Test fun turningOnOneKindLeavesTheOthersAsTheyAre() {
        ShuffleKind.entries.forEach { kind ->
            val settings = Settings().withAutoShuffle(kind, true)
            assertTrue("$kind", settings.autoShuffle(kind))
            ShuffleKind.entries.filter { it != kind }.forEach { other -> assertFalse("$other stays off when $kind is on", settings.autoShuffle(other)) }
        }
    }

    @Test fun turningAKindOffAgainRestoresTheDefaults() {
        ShuffleKind.entries.forEach { kind -> assertEquals(Settings(), Settings().withAutoShuffle(kind, true).withAutoShuffle(kind, false)) }
    }

    @Test fun everyKindHasItsOwnSetting() {
        val all = ShuffleKind.entries.fold(Settings()) { settings, kind -> settings.withAutoShuffle(kind, true) }
        assertTrue(ShuffleKind.entries.all { all.autoShuffle(it) })
        assertEquals(5, ShuffleKind.entries.size)
    }

    @Test fun anAlbumPageAndAnArtistPageHaveAKind() {
        assertEquals(ShuffleKind.ALBUM, ShuffleKind.ofRoute("pages/album?albumId=12"))
        assertEquals(ShuffleKind.ARTIST, ShuffleKind.ofRoute("pages/artist?artistId=7"))
    }

    @Test fun otherPagesHaveNoKind() {
        assertNull(ShuffleKind.ofRoute("pages/mix?mixId=1"))
        assertNull(ShuffleKind.ofRoute("pages/home"))
        assertNull(ShuffleKind.ofRoute("pages/for_you"))
        assertNull(ShuffleKind.ofRoute(""))
    }
}
