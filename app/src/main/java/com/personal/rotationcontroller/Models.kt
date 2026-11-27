package com.personal.rotationcontroller

/**
 * Orientation choices. [rotation] is the value written to Settings.System.USER_ROTATION
 * (Surface.ROTATION_0..3). This mapping assumes a phone whose natural orientation is portrait.
 */
enum class OrientationMode(val id: String, val label: String, val rotation: Int?) {
    SYSTEM_DEFAULT("system", "System default", null),
    PORTRAIT("portrait", "Portrait", 0),
    LANDSCAPE("landscape", "Landscape", 1),
    REVERSE_PORTRAIT("reverse_portrait", "Reverse portrait", 2),
    REVERSE_LANDSCAPE("reverse_landscape", "Reverse landscape", 3),
    AUTO_ROTATE("auto", "Auto rotate", null);

    companion object {
        fun fromId(id: String?): OrientationMode =
            values().firstOrNull { it.id == id } ?: SYSTEM_DEFAULT
    }
}

/** Outcome of the last attempt to apply a rule, shown in the UI. */
enum class RuleStatus { OK, NOT_HONORED, NO_PERMISSION, AUTO_SET, ERROR }

data class AppRule(val packageName: String, val mode: OrientationMode, val enabled: Boolean)

data class AppInfo(val label: String, val packageName: String)
