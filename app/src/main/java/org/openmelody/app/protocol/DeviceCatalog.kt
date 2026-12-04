package org.openmelody.app.protocol

/**
 * Multi-device catalog covering OPPO & OnePlus earbuds supported by HeyMelody over `enco_link`.
 *
 * Devices not listed explicitly are still supported dynamically through `GET_REMOTE_CAPABILITIES`
 * (`0x0100`), `GET_REMOTE_PRODUCT_ID` (`0x010E`), and `GET_DEVICE_CAPA` (`0x011C`).
 */
enum class DeviceBrand(val displayName: String) {
    ONEPLUS("OnePlus"),
    OPPO("OPPO"),
    GENERIC("enco_link Compatible")
}

data class HeyMelodyDeviceModel(
    val id: String,
    val brand: DeviceBrand,
    val displayName: String,
    val nameKeywords: List<String>,
    val productIds: Set<Int> = emptySet(),
    val chipsetHint: String = "BES / HeyMelody",
    val supportsAnc: Boolean = true,
    val supportsTransparency: Boolean = true,
    val supportsSpatialAudio: Boolean = false,
    val supportsLhdc: Boolean = false,
    val supportsBassWave: Boolean = false,
    val supportsManualOta: Boolean = true
)

object DeviceCatalog {
    val models: List<HeyMelodyDeviceModel> = listOf(
        // OnePlus Buds Series
        HeyMelodyDeviceModel(
            id = "oneplus_buds_4",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds 4",
            nameKeywords = listOf("OnePlus Buds 4"),
            productIds = setOf(0x068C10),
            chipsetHint = "BES1502P (Cortex-M33)",
            supportsAnc = true,
            supportsTransparency = true,
            supportsSpatialAudio = true,
            supportsLhdc = true,
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_pro_3",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds Pro 3",
            nameKeywords = listOf("OnePlus Buds Pro 3"),
            chipsetHint = "BES2700 / Dual DAC",
            supportsSpatialAudio = true,
            supportsLhdc = true,
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_3",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds 3",
            nameKeywords = listOf("OnePlus Buds 3"),
            chipsetHint = "BES2700",
            supportsSpatialAudio = true,
            supportsLhdc = true,
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_pro_2",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds Pro 2",
            nameKeywords = listOf("OnePlus Buds Pro 2"),
            chipsetHint = "BES2600 / BES2700",
            supportsSpatialAudio = true,
            supportsLhdc = true,
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_pro",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds Pro",
            nameKeywords = listOf("OnePlus Buds Pro"),
            chipsetHint = "BES2500",
            supportsLhdc = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_z2",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds Z2",
            nameKeywords = listOf("OnePlus Buds Z2"),
            chipsetHint = "BES2500"
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds_z",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds Z",
            nameKeywords = listOf("OnePlus Buds Z"),
            supportsAnc = false,
            supportsTransparency = false
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_buds",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Buds",
            nameKeywords = listOf("OnePlus Buds"),
            supportsAnc = false,
            supportsTransparency = false
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_nord_buds_3_pro",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Nord Buds 3 Pro",
            nameKeywords = listOf("OnePlus Nord Buds 3 Pro", "Nord Buds 3 Pro"),
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_nord_buds_3",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Nord Buds 3",
            nameKeywords = listOf("OnePlus Nord Buds 3", "Nord Buds 3"),
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_nord_buds_2",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Nord Buds 2",
            nameKeywords = listOf("OnePlus Nord Buds 2", "Nord Buds 2"),
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oneplus_nord_buds",
            brand = DeviceBrand.ONEPLUS,
            displayName = "OnePlus Nord Buds",
            nameKeywords = listOf("OnePlus Nord Buds", "Nord Buds"),
            supportsAnc = false,
            supportsTransparency = false
        ),

        // OPPO Enco Series
        HeyMelodyDeviceModel(
            id = "oppo_enco_x3",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco X3 / X3i",
            nameKeywords = listOf("OPPO Enco X3", "Enco X3"),
            chipsetHint = "BES2700",
            supportsSpatialAudio = true,
            supportsLhdc = true,
            supportsBassWave = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_x2",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco X2",
            nameKeywords = listOf("OPPO Enco X2", "Enco X2"),
            chipsetHint = "BES2600",
            supportsLhdc = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_x",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco X",
            nameKeywords = listOf("OPPO Enco X", "Enco X"),
            chipsetHint = "BES2500",
            supportsLhdc = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_free3",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Free3",
            nameKeywords = listOf("OPPO Enco Free3", "Enco Free3"),
            supportsSpatialAudio = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_free2",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Free2",
            nameKeywords = listOf("OPPO Enco Free2", "Enco Free2")
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_air4_pro",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Air4 / Air4 Pro",
            nameKeywords = listOf("OPPO Enco Air4", "Enco Air4"),
            supportsLhdc = true,
            supportsSpatialAudio = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_air3",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Air3 / Air3 Pro",
            nameKeywords = listOf("OPPO Enco Air3", "Enco Air3"),
            supportsSpatialAudio = true
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_air2",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Air2 / Air2 Pro",
            nameKeywords = listOf("OPPO Enco Air2", "Enco Air2")
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_air",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Air",
            nameKeywords = listOf("OPPO Enco Air", "Enco Air"),
            supportsAnc = false,
            supportsTransparency = false
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_buds2",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Buds2",
            nameKeywords = listOf("OPPO Enco Buds2", "Enco Buds2"),
            supportsAnc = false,
            supportsTransparency = false
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_buds",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco Buds",
            nameKeywords = listOf("OPPO Enco Buds", "Enco Buds"),
            supportsAnc = false,
            supportsTransparency = false
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_w51",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco W51",
            nameKeywords = listOf("OPPO Enco W51", "Enco W51")
        ),
        HeyMelodyDeviceModel(
            id = "oppo_enco_w31",
            brand = DeviceBrand.OPPO,
            displayName = "OPPO Enco W31",
            nameKeywords = listOf("OPPO Enco W31", "Enco W31"),
            supportsAnc = false,
            supportsTransparency = false
        )
    )

    val genericModel = HeyMelodyDeviceModel(
        id = "generic_enco_link",
        brand = DeviceBrand.GENERIC,
        displayName = "Dispositivo HeyMelody / enco_link",
        nameKeywords = emptyList(),
        supportsAnc = true,
        supportsTransparency = true,
        supportsSpatialAudio = true,
        supportsLhdc = true,
        supportsBassWave = true
    )

    fun matchByName(bluetoothName: String?): HeyMelodyDeviceModel? {
        if (bluetoothName.isNullOrBlank()) return null
        val lower = bluetoothName.lowercase()
        // Match longest keyword first so "OnePlus Buds Pro 3" beats "OnePlus Buds"
        return models
            .flatMap { m -> m.nameKeywords.map { kw -> kw.lowercase() to m } }
            .sortedByDescending { it.first.length }
            .firstOrNull { (kw, _) -> lower.contains(kw) }
            ?.second
    }

    fun matchByProductId(pid: Int): HeyMelodyDeviceModel? =
        models.firstOrNull { pid in it.productIds }

    fun isLikelyHeyMelodyDevice(bluetoothName: String?): Boolean {
        if (bluetoothName.isNullOrBlank()) return false
        val lower = bluetoothName.lowercase()
        return matchByName(bluetoothName) != null ||
            lower.contains("oneplus") ||
            lower.contains("oppo") ||
            lower.contains("enco") ||
            lower.contains("nord buds")
    }
}
