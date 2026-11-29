package com.deenhustle.app.core.device

import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.SingaporeArea
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.File

class DeviceTest {

    @ParameterizedTest
    @CsvSource(
        "samsung, samsung, SAMSUNG",
        "Xiaomi, Redmi, XIAOMI",
        "Xiaomi, POCO, XIAOMI",
        "OPPO, OPPO, OPPO",
        "realme, realme, OPPO",
        "OnePlus, OnePlus, OPPO",
        "vivo, iQOO, VIVO",
        "HUAWEI, HUAWEI, HUAWEI",
        "HONOR, HONOR, HUAWEI",
        "Google, google, OTHER",
        "motorola, motorola, OTHER",
    )
    fun `detects phone makers and their sub-brands`(manufacturer: String, brand: String, expected: Oem) {
        assertEquals(expected, Oem.detect(manufacturer, brand))
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        "Woodlands, 1.4360, 103.7860",
        "Sembawang, 1.4490, 103.8200",
        "Changi Airport, 1.3644, 103.9915",
        "Sentosa, 1.2494, 103.8303",
        "Tuas, 1.3200, 103.6500",
        "Jurong East, 1.3330, 103.7420",
        "Pulau Ubin, 1.4044, 103.9625",
        "Raffles Place, 1.2840, 103.8510",
        "Reference point, 1.3521, 103.8198",
    )
    fun `places in Singapore are inside`(name: String, lat: Double, lon: Double) {
        assertTrue(SingaporeArea.contains(GeoPoint(lat, lon)), name)
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        "Johor Bahru city, 1.4655, 103.7578",
        "JB CIQ, 1.4630, 103.7650",
        "Pasir Gudang, 1.4700, 103.9000",
        "Batam, 1.1300, 104.0530",
        "Kuala Lumpur, 3.1390, 101.6869",
        "Gelang Patah, 1.4500, 103.5900",
    )
    fun `places outside Singapore are outside`(name: String, lat: Double, lon: Double) {
        assertFalse(SingaporeArea.contains(GeoPoint(lat, lon)), name)
    }

    private val bundled: OemGuides by lazy {
        // content/ is the repo-level content folder; tests run from core/.
        OemGuides.parse(File("../content/oem_guides.json").readText())
    }

    @Test
    fun `bundled guides cover every maker with sourced, non-empty steps`() {
        Oem.entries.forEach { assertTrue(bundled.forOem(it).steps.isNotEmpty(), it.name) }
        assertTrue(bundled.source.isNotBlank())
        assertEquals("Never sleeping apps", bundled.forOem(Oem.SAMSUNG).steps.map { it.settingName }.first { it == "Never sleeping apps" })
        assertTrue(bundled.forOem(Oem.XIAOMI).steps.any { it.settingName == "No restrictions" })
        assertTrue(bundled.forOem(Oem.XIAOMI).steps.any { it.settingName == "Autostart" })
    }

    @Test
    fun `every guide and step has Malay text`() {
        bundled.guides.forEach { g ->
            assertTrue(!g.titleMs.isNullOrBlank() && !g.appliesToMs.isNullOrBlank(), g.oem.name)
            g.steps.forEach { assertTrue(!it.titleMs.isNullOrBlank() && !it.bodyMs.isNullOrBlank(), "${g.oem}: ${it.title}") }
        }
        assertEquals("Hidupkan Autostart", bundled.forOem(Oem.XIAOMI).steps.first().title(malay = true))
        assertEquals("Turn on Autostart", bundled.forOem(Oem.XIAOMI).steps.first().title(malay = false))
    }

    @Test
    fun `guides without a fallback or source are rejected`() {
        assertThrows<IllegalArgumentException> {
            OemGuides.parse("""{"source":"x","reviewedOn":"2026-11-29","guides":[{"oem":"SAMSUNG","title":"t","appliesTo":"a","steps":[{"title":"s","body":"b"}]}]}""")
        }
        assertThrows<IllegalArgumentException> {
            OemGuides.parse(File("../content/oem_guides.json").readText().replaceFirst(Regex("\"source\": \"[^\"]*\""), "\"source\": \"\""))
        }
    }
}
