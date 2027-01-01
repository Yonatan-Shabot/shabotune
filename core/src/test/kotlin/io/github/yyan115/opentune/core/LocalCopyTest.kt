package io.github.yyan115.opentune.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCopyTest {
    private val tidal = Track("12345", "Halo", "Beyoncé", "I Am... Sasha Fierce", durationMs = 261_000)

    private fun file(id: String, title: String = "Halo", artist: String = "Beyoncé", album: String = "I Am... Sasha Fierce", durationMs: Long = 261_000,
        addedAt: Long = 1_000, localUri: String? = "content://files/$id") =
        Track("local:$id", title, artist, album, durationMs = durationMs, addedAt = addedAt, localUri = localUri)

    // Which refusals let a copy play.

    @Test fun aTrackThatTidalDoesNotOfferMayBeReplaced() {
        for (problem in listOf(Problem.TRACK_UNAVAILABLE, Problem.HTTP_NOT_FOUND, Problem.HTTP_FORBIDDEN, Problem.PREVIEW_ONLY))
            assertTrue("$problem", LocalCopy.replaces(ServiceException(404, "refused", problem)))
    }

    @Test fun aFailureThatPassesByIsNotReplaced() {
        for (problem in listOf(Problem.HTTP_RATE_LIMIT, Problem.HTTP_SERVER, Problem.SESSION_EXPIRED, Problem.HTTP_OTHER, Problem.LOSSY_AUDIO,
            Problem.NOT_AVAILABLE_OFFLINE, Problem.STREAM_INVALID, Problem.UNREADABLE_RESPONSE))
            assertFalse("$problem", LocalCopy.replaces(ServiceException(500, "failed", problem)))
    }

    @Test fun theStatusAloneDecidesForAnErrorWithoutAProblem() {
        assertTrue(LocalCopy.replaces(ServiceException(403, "forbidden")))
        assertTrue(LocalCopy.replaces(ServiceException(404, "gone")))
        assertFalse(LocalCopy.replaces(ServiceException(429, "slow down")))
        assertFalse(LocalCopy.replaces(ServiceException(503, "busy")))
    }

    // The label of a copy.

    @Test fun theLabelPutsTheMarkBeforeTheFormatOfTheFile() {
        assertEquals("LOCAL · FLAC · 24-bit · 96 kHz", LocalCopy.label("FLAC · 24-bit · 96 kHz"))
        assertEquals("LOCAL · MP3", LocalCopy.label("  MP3  "))
    }

    @Test fun aFileWithoutAFormatHasTheMarkAlone() {
        assertEquals("LOCAL", LocalCopy.label(null))
        assertEquals("LOCAL", LocalCopy.label(""))
        assertEquals("LOCAL", LocalCopy.label("   "))
    }

    @Test fun theMarkIsRecognised() {
        assertTrue(LocalCopy.isLocalCopy("LOCAL"))
        assertTrue(LocalCopy.isLocalCopy("LOCAL · FLAC"))
        assertTrue(LocalCopy.isLocalCopy(LocalCopy.label("ALAC · 16-bit · 44.1 kHz")))
    }

    @Test fun otherLabelsAreNotACopy() {
        assertFalse(LocalCopy.isLocalCopy(null))
        assertFalse(LocalCopy.isLocalCopy(""))
        assertFalse(LocalCopy.isLocalCopy("FLAC · 24-bit · 96 kHz"))
        assertFalse(LocalCopy.isLocalCopy("LOCALFLAC"))
        assertFalse(LocalCopy.isLocalCopy("local · FLAC"))
        assertFalse(LocalCopy.isLocalCopy("FLAC · LOCAL"))
    }

    @Test fun theLabelOfTheFileComesBackWithoutTheMark() {
        assertEquals("FLAC · 24-bit · 96 kHz", LocalCopy.fileLabel("LOCAL · FLAC · 24-bit · 96 kHz"))
        assertEquals("", LocalCopy.fileLabel("LOCAL"))
        assertEquals("FLAC · 24-bit", LocalCopy.fileLabel("FLAC · 24-bit"))
        assertEquals("LOCALFLAC", LocalCopy.fileLabel("LOCALFLAC"))
    }

    // How a title or an album is compared.

    @Test fun caseAccentsAndPunctuationAreLeftOut() {
        assertEquals("i am sasha fierce", LocalCopy.name("I Am... Sasha Fierce"))
        assertEquals("cafe del mar", LocalCopy.name("Café  Del-Mar!"))
        assertEquals("motley crue", LocalCopy.name("MÖTLEY CRÜE"))
    }

    @Test fun anAmpersandIsTheWordAnd() {
        assertEquals(LocalCopy.name("Rock and Roll"), LocalCopy.name("Rock & Roll"))
    }

    @Test fun whatIsInBracketsIsLeftOut() {
        assertEquals("halo", LocalCopy.name("Halo (Remastered 2011)"))
        assertEquals("halo", LocalCopy.name("Halo [Explicit]"))
        assertEquals("halo", LocalCopy.name("Halo (feat. Someone) [Live]"))
        assertEquals("abbey road", LocalCopy.name("Abbey Road (Super Deluxe Edition)"))
    }

    @Test fun aFeaturedArtistInTheTitleIsLeftOut() {
        assertEquals("halo", LocalCopy.name("Halo feat. Someone"))
        assertEquals("halo", LocalCopy.name("Halo ft. Someone Else"))
        assertEquals("halo", LocalCopy.name("Halo featuring Someone"))
        assertEquals("halo", LocalCopy.name("Halo ft Someone"))
    }

    @Test fun aWordThatOnlyContainsFeatStays() {
        assertEquals("defeat", LocalCopy.name("Defeat"))
        assertEquals("feather", LocalCopy.name("Feather"))
    }

    @Test fun theWordsOfAVersionAfterADashAreLeftOut() {
        assertEquals("halo", LocalCopy.name("Halo - Remastered 2011"))
        assertEquals("halo", LocalCopy.name("Halo - Radio Edit"))
        assertEquals("halo", LocalCopy.name("Halo – Live at Wembley"))
        assertEquals("halo", LocalCopy.name("Halo — Mono Version"))
        assertEquals("sasha fierce", LocalCopy.name("Sasha Fierce - Single"))
        assertEquals("sasha fierce", LocalCopy.name("Sasha Fierce - EP"))
        assertEquals("sasha fierce", LocalCopy.name("Sasha Fierce - Deluxe Edition"))
    }

    @Test fun otherWordsAfterADashStay() {
        assertEquals("halo part 2", LocalCopy.name("Halo - Part 2"))
        assertEquals("one two", LocalCopy.name("One - Two"))
    }

    @Test fun aDashInsideAWordStays() {
        assertEquals("x ray", LocalCopy.name("X-Ray"))
        assertEquals("anti hero", LocalCopy.name("Anti-Hero"))
    }

    @Test fun aNameThatIsOnlyBracketsKeepsThem() {
        assertEquals("intro", LocalCopy.name("(Intro)"))
        assertEquals("untitled", LocalCopy.name("[Untitled]"))
    }

    @Test fun anEmptyNameStaysEmpty() {
        assertEquals("", LocalCopy.name(""))
        assertEquals("", LocalCopy.name("..."))
    }

    // How artists are compared.

    @Test fun theSameArtistMatchesWhateverTheCaseAndAccents() {
        assertTrue(LocalCopy.sameArtist("Beyoncé", "beyonce"))
        assertTrue(LocalCopy.sameArtist("AC/DC", "ac dc"))
        assertTrue(LocalCopy.sameArtist("Simon & Garfunkel", "Simon and Garfunkel"))
    }

    @Test fun oneSharedArtistIsEnough() {
        assertTrue(LocalCopy.sameArtist("Beyoncé, Jay-Z", "Beyoncé"))
        assertTrue(LocalCopy.sameArtist("Beyoncé feat. Jay-Z", "Jay-Z"))
        assertTrue(LocalCopy.sameArtist("Beyoncé; Shakira", "Shakira & Someone"))
        assertTrue(LocalCopy.sameArtist("Daft Punk / Pharrell", "Pharrell Williams ft. Daft Punk"))
    }

    @Test fun differentArtistsDoNotMatch() {
        assertFalse(LocalCopy.sameArtist("Beyoncé", "Rihanna"))
        assertFalse(LocalCopy.sameArtist("Beyoncé, Jay-Z", "Rihanna, Drake"))
    }

    @Test fun anEmptyArtistMatchesNothing() {
        assertFalse(LocalCopy.sameArtist("", ""))
        assertFalse(LocalCopy.sameArtist("", "Beyoncé"))
        assertFalse(LocalCopy.sameArtist("...", "..."))
    }

    // A whole match.

    @Test fun theSameTitleArtistAndAlbumMatch() {
        assertTrue(LocalCopy.matches(tidal, file("a")))
        assertTrue(LocalCopy.matches(tidal, file("b", title = "Halo (Remastered)", artist = "BEYONCE", album = "I Am Sasha Fierce - Deluxe Edition")))
    }

    @Test fun anotherTitleDoesNotMatch() {
        assertFalse(LocalCopy.matches(tidal, file("a", title = "Halo Halo")))
    }

    @Test fun anotherArtistDoesNotMatch() {
        assertFalse(LocalCopy.matches(tidal, file("a", artist = "Walk off the Earth")))
    }

    @Test fun anotherAlbumDoesNotMatch() {
        assertFalse(LocalCopy.matches(tidal, file("a", album = "Live at Wembley")))
        assertFalse(LocalCopy.matches(tidal, file("a", album = "")))
    }

    @Test fun aTrackWithoutATitleOrAnAlbumMatchesNothing() {
        assertFalse(LocalCopy.matches(tidal.copy(album = ""), file("a", album = "")))
        assertFalse(LocalCopy.matches(tidal.copy(title = ""), file("a", title = "")))
        assertFalse(LocalCopy.matches(tidal.copy(title = "..."), file("a", title = "...")))
    }

    // Finding the copy.

    @Test fun theMatchingFileIsFound() {
        val copy = file("copy")
        assertEquals(copy, LocalCopy.find(tidal, listOf(file("other", title = "Single Ladies"), copy)))
    }

    @Test fun nothingIsFoundWithoutAMatch() {
        assertNull(LocalCopy.find(tidal, listOf(file("other", title = "Single Ladies"))))
        assertNull(LocalCopy.find(tidal, emptyList()))
    }

    @Test fun aDownloadIsNotACopy() {
        val download = Track("999", "Halo", "Beyoncé", "I Am... Sasha Fierce", localUri = "content://downloads/999")
        assertNull(LocalCopy.find(tidal, listOf(download)))
    }

    @Test fun aFileWithoutAPlaceOnTheDeviceIsNotACopy() {
        assertNull(LocalCopy.find(tidal, listOf(file("gone", localUri = null))))
    }

    @Test fun theCopyWithTheClosestLengthWins() {
        val far = file("far", durationMs = 300_000, addedAt = 1)
        val close = file("close", durationMs = 262_000, addedAt = 2)
        assertEquals(close, LocalCopy.find(tidal, listOf(far, close)))
        assertEquals(close, LocalCopy.find(tidal, listOf(close, far)))
    }

    @Test fun aShorterAndALongerCopyAreComparedByTheirDifference() {
        val shorter = file("shorter", durationMs = 259_000, addedAt = 1)
        val longer = file("longer", durationMs = 262_000, addedAt = 2)
        assertEquals("1 second longer is closer than 2 seconds shorter", longer, LocalCopy.find(tidal, listOf(shorter, longer)))
    }

    @Test fun aCopyOfUnknownLengthComesAfterOneOfKnownLength() {
        // The known copy is further off than the whole length of the track, so a length of zero would win if it counted as a length.
        val unknown = file("unknown", durationMs = 0, addedAt = 1)
        val known = file("known", durationMs = 600_000, addedAt = 2)
        assertEquals(known, LocalCopy.find(tidal, listOf(unknown, known)))
    }

    @Test fun aTrackOfUnknownLengthTakesTheCopyThatWasAddedFirst() {
        // The copy that was added first is the longer one, so a length of zero for the track would pick the other.
        val later = file("later", durationMs = 100_000, addedAt = 20)
        val first = file("first", durationMs = 300_000, addedAt = 10)
        assertEquals(first, LocalCopy.find(tidal.copy(durationMs = 0), listOf(later, first)))
    }

    @Test fun ofCopiesOfTheSameLengthTheOneAddedFirstWins() {
        val later = file("later", addedAt = 20)
        val first = file("first", addedAt = 10)
        assertEquals(first, LocalCopy.find(tidal, listOf(later, first)))
        assertEquals(first, LocalCopy.find(tidal, listOf(first, later)))
    }

    @Test fun copiesThatAreAlikeInEverythingAreChosenByIdSoTheChoiceNeverChanges() {
        val b = file("b"); val a = file("a")
        assertEquals(a, LocalCopy.find(tidal, listOf(b, a)))
        assertEquals(a, LocalCopy.find(tidal, listOf(a, b)))
    }

    // The index that a long list uses.

    @Test fun oneIndexFindsTheCopiesOfManyTracks() {
        val halo = file("halo")
        val ladies = file("ladies", title = "Single Ladies (Put a Ring on It)", album = "I Am... Sasha Fierce - Deluxe Edition")
        val index = LocalCopy.index(listOf(halo, ladies, file("other", title = "Irreplaceable", album = "B'Day")))
        assertEquals(halo, index.find(tidal))
        assertEquals(ladies, index.find(Track("2", "Single Ladies", "Beyoncé", "I Am... Sasha Fierce")))
        assertNull(index.find(Track("3", "Halo", "Beyoncé", "Another Album")))
        assertNull(index.find(Track("4", "Halo", "Someone Else", "I Am... Sasha Fierce")))
    }

    @Test fun theIndexChoosesAsFindDoes() {
        val far = file("far", durationMs = 300_000, addedAt = 1)
        val close = file("close", durationMs = 262_000, addedAt = 2)
        val index = LocalCopy.index(listOf(far, close))
        assertEquals(close, index.find(tidal))
        assertEquals(LocalCopy.find(tidal, listOf(far, close)), index.find(tidal))
    }

    @Test fun theIndexFindsNothingForATrackWithoutATitleOrAnAlbum() {
        val index = LocalCopy.index(listOf(file("blank", title = "", album = "")))
        assertNull(index.find(tidal.copy(title = "", album = "")))
        assertNull(index.find(tidal.copy(album = "")))
        assertNull(index.find(tidal.copy(title = "")))
    }

    @Test fun anIndexOfDownloadsOrOfNothingIsEmpty() {
        assertTrue(LocalCopy.index(emptyList()).isEmpty)
        assertTrue(LocalCopy.index(listOf(Track("999", "Halo", "Beyoncé", "I Am... Sasha Fierce", localUri = "content://downloads/999"))).isEmpty)
        assertTrue(LocalCopy.index(listOf(file("gone", localUri = null))).isEmpty)
        assertFalse(LocalCopy.index(listOf(file("halo"))).isEmpty)
    }
}
