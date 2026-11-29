package com.deenhustle.app.oem

import android.content.Context
import android.os.Build
import com.deenhustle.app.core.device.Oem
import com.deenhustle.app.core.device.OemGuide
import com.deenhustle.app.core.device.OemGuides
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Reads `content/oem_guides.json` (bundled as an asset) and picks this phone's guide (FR-14). */
@Singleton
class OemGuideRepository @Inject constructor(@param:ApplicationContext private val context: Context) {

    val oem: Oem = Oem.detect(Build.MANUFACTURER, Build.BRAND)

    private val guides: OemGuides by lazy {
        OemGuides.parse(context.assets.open("oem_guides.json").bufferedReader().use { it.readText() })
    }

    fun guideForThisPhone(): OemGuide = guides.forOem(oem)

    val reviewedOn: String get() = guides.reviewedOn
}
