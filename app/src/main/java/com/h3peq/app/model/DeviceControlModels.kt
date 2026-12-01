package com.h3peq.app.model

enum class AncMode(val code: Byte, val label: String) {
    OFF(0x00, "Выкл"),
    ANC(0x01, "ANC"),
    TRANSPARENCY(0x02, "Прозрачн.");

    companion object {
        fun fromByte(value: Int): AncMode =
            entries.firstOrNull { (it.code.toInt() and 0xFF) == value } ?: OFF
    }
}

data class H3DeviceState(
    val batteryLeft: Int? = null,
    val batteryRight: Int? = null,
    val batteryCase: Int? = null,
    val ancMode: AncMode = AncMode.OFF,
    val gameMode: Boolean = false,
    val disableTouch: Boolean = false,
    val ldac: Boolean = false,
    val multipoint: Boolean = false,
    val leAudio: Boolean = false,
    val firmware: String = ""
)

data class ControlOpResult(
    val ok: Boolean,
    val state: H3DeviceState,
    val message: String
)
