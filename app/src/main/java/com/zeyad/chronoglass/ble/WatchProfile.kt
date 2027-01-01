package com.zeyad.chronoglass.ble

import java.util.UUID

enum class WatchModel(
    val displayName: String,
    val chipset: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val supportsWhatsAppReply: Boolean
) {
    HK12_PRO_MAX("HK12 Pro Max", "SF32LB525 • OS27", 410, 494, true),
    HK11_PRO_MAX("HK11 Pro Max", "SF32LB525 • OS26", 410, 494, false),
    GENERIC_WEARFIT("HK / WearFit Watch", "SiFli / WearFit BLE", 410, 494, false);

    val resolutionLabel: String get() = "${screenWidth}x${screenHeight} AMOLED"

    companion object {
        fun detectFromName(name: String?): WatchModel {
            val upper = name?.uppercase() ?: return GENERIC_WEARFIT
            return when {
                upper.contains("HK12") || upper.contains("HK 12") -> HK12_PRO_MAX
                upper.contains("HK11") || upper.contains("HK 11") -> HK11_PRO_MAX
                else -> GENERIC_WEARFIT
            }
        }

        fun isLikelyWearFitWatch(name: String?): Boolean {
            val upper = name?.uppercase() ?: return false
            if (upper.contains("XIAOMI") || upper.contains("MI BAND") || upper.contains("SMART BAND") || upper.contains("ORAIMO") || upper.contains("AIRPODS")) {
                return false
            }
            return upper.contains("HK12") || upper.contains("HK11") ||
                upper.contains("HK10") || upper.contains("HK9") ||
                upper.contains("HK ") || upper.contains("WEARFIT") ||
                upper.contains("SIFLI") || upper.contains("WATCH")
        }
    }
}

object KnownGattUuids {
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL_CHAR: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    val HEART_RATE_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    val NORDIC_UART_SERVICE: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_WRITE: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_NOTIFY: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
    const val WEARFIT_VENDOR_WRITE_SHORT = "33f3"
    const val WEARFIT_VENDOR_NOTIFY_SHORT = "33f4"
}
