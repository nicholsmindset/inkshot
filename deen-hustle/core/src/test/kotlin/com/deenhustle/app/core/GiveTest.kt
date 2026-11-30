package com.deenhustle.app.core

import com.deenhustle.app.core.give.GiveContent
import com.deenhustle.app.core.give.GiveLink
import com.deenhustle.app.core.give.PayItForward
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

class GiveTest {
    @Test
    fun bundledFileIsValid() {
        val c = GiveContent.parse(File(System.getProperty("content.dir"), "give.json").readText())
        assertTrue(c.source.isNotBlank())
    }

    @Test
    fun emptyLinkHidesTheCard() {
        assertEquals(false, GiveLink().enabled)
    }

    @Test
    fun aLinkMustBeHttpsAndDescribed() {
        fun bad(l: GiveLink) = assertThrows<IllegalArgumentException> { GiveContent.validate(GiveContent("s", l)) }
        bad(GiveLink("Hastras", "Funds mosque projects.", "http://example.org"))
        bad(GiveLink("", "Funds mosque projects.", "https://example.org"))
        bad(GiveLink("Hastras", "", "https://example.org"))
        GiveContent.validate(GiveContent("s", GiveLink("Hastras", "Funds mosque projects.", "https://example.org/give")))
    }

    @Test
    fun playStoreLinkUsesThePackage() {
        assertEquals("https://play.google.com/store/apps/details?id=com.deenhustle.app", PayItForward.playStoreUrl("com.deenhustle.app"))
    }
}
