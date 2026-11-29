package com.deenhustle.app.core.device

/** Phone makers whose battery managers are known to stop background alarms (FR-14). */
enum class Oem { SAMSUNG, XIAOMI, OPPO, VIVO, HUAWEI, OTHER;

    companion object {
        /**
         * From `Build.MANUFACTURER` and `Build.BRAND`. Groups sub-brands that share a battery manager:
         * Xiaomi/Redmi/POCO (MIUI/HyperOS), Oppo/Realme/OnePlus (ColorOS), Huawei/Honor (EMUI/MagicOS).
         */
        fun detect(manufacturer: String?, brand: String?): Oem {
            val names = listOfNotNull(manufacturer, brand).map { it.trim().lowercase() }
            fun any(vararg keys: String) = names.any { n -> keys.any { n.contains(it) } }
            return when {
                any("samsung") -> SAMSUNG
                any("xiaomi", "redmi", "poco") -> XIAOMI
                any("oppo", "realme", "oneplus") -> OPPO
                any("vivo", "iqoo") -> VIVO
                any("huawei", "honor") -> HUAWEI
                else -> OTHER
            }
        }
    }
}
