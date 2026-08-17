package com.knapsec.rhythm.reliability

import android.os.Build

/**
 * Manufacturer-specific instructions for keeping Rhythm alive.
 *
 * This exists because of the single most common way a reminder app fails: it works
 * perfectly for three days, then the phone's battery manager decides it is idle and
 * stops waking it, and the user concludes the app is broken. Every manufacturer does
 * this differently, and none of it is detectable through a public API — there is no
 * "am I in Samsung's sleeping apps list?" call.
 *
 * So the honest approach is to detect the *manufacturer*, show only the steps that
 * apply to that phone, and be specific enough that the user can follow them without
 * hunting. A generic list covering six brands is a list nobody reads.
 *
 * Kept as plain data with no Android UI dependency so the routing logic is unit-testable
 * and the copy is reviewable in one place.
 */
data class GuidanceStep(
    val title: String,
    val detail: String,
    /** True when skipping this step will most likely stop reminders entirely. */
    val critical: Boolean = false,
)

data class DeviceGuidance(
    val vendorName: String,
    val steps: List<GuidanceStep>,
    /** dontkillmyapp.com is community-maintained and outlives any list hardcoded here. */
    val referenceUrl: String,
) {
    companion object {

        fun forThisDevice(
            manufacturer: String = Build.MANUFACTURER,
            model: String = Build.MODEL,
        ): DeviceGuidance = forVendor(manufacturer, model)

        fun forVendor(manufacturer: String, model: String = ""): DeviceGuidance {
            val m = manufacturer.lowercase().trim()
            return when {
                m.contains("samsung") -> samsung()
                m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> xiaomi()
                m.contains("oneplus") -> onePlus()
                m.contains("oppo") || m.contains("realme") -> oppo(manufacturer)
                m.contains("vivo") || m.contains("iqoo") -> vivo()
                m.contains("huawei") || m.contains("honor") -> huawei()
                m.contains("google") -> pixel()
                else -> generic(manufacturer.ifBlank { "your phone" }, model)
            }
        }

        /**
         * Ranked worst offender by a wide margin, and the one Rhythm is developed
         * against. "Put unused apps to sleep" is on by default and will silence a
         * reminder app within days.
         */
        private fun samsung() = DeviceGuidance(
            vendorName = "Samsung",
            referenceUrl = "https://dontkillmyapp.com/samsung",
            steps = listOf(
                GuidanceStep(
                    title = "Turn off \"Put unused apps to sleep\"",
                    detail = "Settings → Battery → Background usage limits. This one setting is the most common reason reminders stop after a few days.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Remove Rhythm from Sleeping apps",
                    detail = "Same screen — check both \"Sleeping apps\" and \"Deep sleeping apps\", and add Rhythm to \"Never sleeping apps\".",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Set battery usage to Unrestricted",
                    detail = "Settings → Apps → Rhythm → Battery → Unrestricted.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Re-check after a One UI update",
                    detail = "Major Samsung updates have been known to quietly reset these. Rhythm will warn you if it notices nothing has fired.",
                ),
            ),
        )

        private fun xiaomi() = DeviceGuidance(
            vendorName = "Xiaomi / Redmi / POCO",
            referenceUrl = "https://dontkillmyapp.com/xiaomi",
            steps = listOf(
                GuidanceStep(
                    title = "Enable Autostart",
                    detail = "Security app → Permissions → Autostart → turn on for Rhythm. Without this, reminders stop completely after a reboot.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Set battery saver to \"No restrictions\"",
                    detail = "Settings → Apps → Manage apps → Rhythm → Battery saver → No restrictions.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Lock Rhythm in Recents",
                    detail = "Open Recents, pull down on the Rhythm card and tap the padlock. MIUI clears unlocked apps aggressively.",
                ),
            ),
        )

        private fun onePlus() = DeviceGuidance(
            vendorName = "OnePlus",
            referenceUrl = "https://dontkillmyapp.com/oneplus",
            steps = listOf(
                GuidanceStep(
                    title = "Set battery to \"Don't optimise\"",
                    detail = "Settings → Battery → Battery optimisation → Rhythm → Don't optimise.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Allow background running",
                    detail = "Settings → Apps → Rhythm → Battery → Allow background activity.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Re-check after a system update",
                    detail = "OxygenOS is documented to reset these on major updates.",
                ),
            ),
        )

        private fun oppo(manufacturer: String) = DeviceGuidance(
            vendorName = if (manufacturer.lowercase().contains("realme")) "Realme" else "OPPO",
            referenceUrl = "https://dontkillmyapp.com/oppo",
            steps = listOf(
                GuidanceStep(
                    title = "Enable Auto-launch",
                    detail = "Settings → App management → Rhythm → Auto-launch. Required for reminders to survive a reboot.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Allow background running",
                    detail = "Settings → Battery → App battery management → Rhythm → Allow background running.",
                    critical = true,
                ),
            ),
        )

        private fun vivo() = DeviceGuidance(
            vendorName = "vivo / iQOO",
            referenceUrl = "https://dontkillmyapp.com/vivo",
            steps = listOf(
                GuidanceStep(
                    title = "Enable Autostart",
                    detail = "i Manager → App manager → Autostart manager → turn on for Rhythm.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Allow high background power use",
                    detail = "Settings → Battery → Background power consumption management → Rhythm → Allow.",
                    critical = true,
                ),
            ),
        )

        private fun huawei() = DeviceGuidance(
            vendorName = "Huawei / Honor",
            referenceUrl = "https://dontkillmyapp.com/huawei",
            steps = listOf(
                GuidanceStep(
                    title = "Set App launch to Manage manually",
                    detail = "Phone Manager → App launch → Rhythm → switch off automatic, then enable all three: auto-launch, secondary launch, run in background.",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Turn off battery optimisation",
                    detail = "Settings → Battery → App launch.",
                    critical = true,
                ),
            ),
        )

        /** The easy case. Stock Android honours the standard APIs. */
        private fun pixel() = DeviceGuidance(
            vendorName = "Google Pixel",
            referenceUrl = "https://dontkillmyapp.com/google",
            steps = listOf(
                GuidanceStep(
                    title = "Allow unrestricted battery use",
                    detail = "Settings → Apps → Rhythm → Battery → Unrestricted. Rhythm can ask for this directly — use the button above.",
                ),
                GuidanceStep(
                    title = "That's genuinely it",
                    detail = "Stock Android respects the alarm APIs Rhythm uses, so nothing else is needed.",
                ),
            ),
        )

        private fun generic(vendor: String, model: String) = DeviceGuidance(
            vendorName = vendor.replaceFirstChar { it.uppercase() } +
                if (model.isNotBlank()) " $model" else "",
            referenceUrl = "https://dontkillmyapp.com/",
            steps = listOf(
                GuidanceStep(
                    title = "Allow unrestricted battery use",
                    detail = "Settings → Apps → Rhythm → Battery → Unrestricted (wording varies by phone).",
                    critical = true,
                ),
                GuidanceStep(
                    title = "Look for an autostart or auto-launch setting",
                    detail = "Many manufacturers add one outside the standard Android settings, usually in a \"Security\" or \"Phone Manager\" app. Enable it for Rhythm.",
                ),
                GuidanceStep(
                    title = "Check dontkillmyapp.com for your phone",
                    detail = "It is community-maintained and covers far more devices than any list built into an app.",
                ),
            ),
        )
    }
}
