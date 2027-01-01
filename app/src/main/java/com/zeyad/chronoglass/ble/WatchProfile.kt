package com.zeyad.chronoglass.ble

import java.util.UUID

enum class WatchModel(
    val displayName: String,
    val chipset: String,
    val resolution: String,
    val supportsWhatsAppReply: Boolean
) {
    HK12_PRO_MAX("HK12 Pro Max", "SF32LB525 (OS27)", "410x494 AMOLED", true),
    HK11_PRO_MAX("HK11 Pro Max", "SF32LB525 (OS26)", "485x520 AMOLED", false),
    GENERIC_WEARFIT("HK / WearFit Watch", "SiFli / WearFit BLE", "AMOLED", false);

    companion object {
        fun detectFromName(name: String?): WatchModel {
            val upper = name?.uppercase() ?: return GENERIC_WEARFIT
            return when {
                upper.contains("HK12") || upper.contains("HK 12") -> HK12_PRO_MAX
                upper.contains("HK11") || upper.contains("HK 11") -> HK11_PRO_MAX
                else -> GENERIC_WEARFIT
            }
        }
    }
}

object KnownGattUuids {
    // Client Characteristic Configuration Descriptor (CCCD)
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // Standard BLE Services
    val BATTERY_SERVICE: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL_CHAR: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    val HEART_RATE_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    val HEART_RATE_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    val DEVICE_INFO_SERVICE: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
    val CURRENT_TIME_SERVICE: UUID = UUID.fromString("00001805-0000-1000-8000-00805f9b34fb")
    val CURRENT_TIME_CHAR: UUID = UUID.fromString("00002a2b-0000-1000-8000-00805f9b34fb")

    // Known WearFit Pro / SiFli SF32LB525 / Chronos Candidate Command Channels
    val NORDIC_UART_SERVICE: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_WRITE: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_NOTIFY: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")

    // WearFit Pro Alternate Vendor Command Channel (0x33F3 write / 0x33F4 notify)
    val WEARFIT_VENDOR_WRITE_SHORT = "33f3"
    val WEARFIT_VENDOR_NOTIFY_SHORT = "33f4"

    // Common SiFli / Chinese Smartwatch Vendor Services
    val VENDOR_FEE7_SHORT = "fee7"
    val VENDOR_FFF0_SHORT = "fff0"
    val VENDOR_0001_SHORT = "6e400001"
}
