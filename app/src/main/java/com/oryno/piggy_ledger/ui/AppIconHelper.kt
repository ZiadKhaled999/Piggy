package com.oryno.piggy_ledger.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.oryno.piggy_ledger.MainActivity
import com.oryno.piggy_ledger.R

object AppIconHelper {
    const val ICON_WOW = "wow"
    const val ICON_HAA = "haa"
    const val ICON_WEIRD = "weird"
    const val ICON_CLASSIC = "classic"
    const val ICON_SEARCH = "search"
    const val ICON_SWIM = "swim"

    data class AppIconOption(
        val key: String,
        val drawableRes: Int
    )

    val AVAILABLE_ICONS = listOf(
        AppIconOption(ICON_HAA, R.drawable.haa),
        AppIconOption(ICON_WEIRD, R.drawable.weird),
        AppIconOption(ICON_CLASSIC, R.drawable.classic),
        AppIconOption(ICON_WOW, R.drawable.wow),
        AppIconOption(ICON_SEARCH, R.drawable.search_logo),
        AppIconOption(ICON_SWIM, R.drawable.swim_logo)
    )

    fun applyAppIcon(context: Context, targetKey: String, restart: Boolean = true) {
        val pm = context.packageManager
        val pkg = context.packageName

        val aliases = mapOf(
            ICON_WOW to "$pkg.MainActivityWow",
            ICON_HAA to "$pkg.MainActivityHaa",
            ICON_WEIRD to "$pkg.MainActivityWeird",
            ICON_CLASSIC to "$pkg.MainActivityClassic",
            ICON_SEARCH to "$pkg.MainActivitySearch",
            ICON_SWIM to "$pkg.MainActivitySwim"
        )

        for ((key, className) in aliases) {
            val component = ComponentName(pkg, className)
            val state = if (key == targetKey) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            try {
                pm.setComponentEnabledSetting(
                    component,
                    state,
                    PackageManager.DONT_KILL_APP
                )
            } catch (e: Exception) {
                android.util.Log.e("AppIconHelper", "Failed setting component state for $className", e)
            }
        }

        if (restart) {
            try {
                val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: Intent(context, MainActivity::class.java)
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(launchIntent)
                Runtime.getRuntime().exit(0)
            } catch (e: Exception) {
                android.util.Log.e("AppIconHelper", "Failed to restart app after changing icon", e)
            }
        }
    }
}
