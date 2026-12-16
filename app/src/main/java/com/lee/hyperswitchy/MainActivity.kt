package com.lee.hyperswitchy

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lee.hyperswitchy.ui.theme.HyperSwitchyTheme

class MainActivity : ComponentActivity() {
    private val model by viewModels<AssistantViewModel>()
    private val preferences by lazy { getSharedPreferences("appearance", MODE_PRIVATE) }
    private var themeMode by mutableIntStateOf(0)
    private var dynamic by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        themeMode = preferences.getInt("theme", 0)
        dynamic = preferences.getBoolean("dynamic", true)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            HyperSwitchyTheme(dark, dynamic) {
                HyperSwitchy(
                    model = model,
                    state = state,
                    theme = themeMode,
                    dynamic = dynamic,
                    onTheme = {
                        themeMode = it
                        preferences.edit { putInt("theme", it) }
                    },
                    onDynamic = {
                        dynamic = it
                        preferences.edit { putBoolean("dynamic", it) }
                    },
                    onAccess = { authorize(state.access) },
                    onBattery = ::openAppBattery,
                    onGestures = ::openGestures,
                    onLink = ::browse
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    private fun launch(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: android.content.ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun browse(url: String) {
        if (!launch(Intent(Intent.ACTION_VIEW, url.toUri()))) {
            Toast.makeText(this, R.string.no_activity, Toast.LENGTH_SHORT).show()
        }
    }

    private fun authorize(access: Access) {
        when (access) {
            Access.Pending -> model.requestPermission()
            Access.Missing -> browse("https://shizuku.rikka.app/download/")
            Access.Stopped, Access.Denied -> {
                val intent = packageManager.getLaunchIntentForPackage(SHIZUKU)
                if (intent == null || !launch(intent)) {
                    Toast.makeText(this, R.string.no_activity, Toast.LENGTH_SHORT).show()
                }
            }
            else -> model.refresh()
        }
    }

    private fun openAppBattery(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
        if (launch(intent)) {
            Toast.makeText(this, R.string.battery_hint, Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, R.string.no_activity, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openGestures() {
        val intent = Intent().setClassName("com.android.settings", "com.android.settings.SubSettings")
            .putExtra(":settings:show_fragment_title", getString(R.string.gestures))
            .putExtra(":settings:show_fragment", "com.android.settings.GestureShortcutSettingsFragment")
        if (!launch(intent)) {
            launch(Intent(Settings.ACTION_SETTINGS))
            Toast.makeText(this, R.string.gesture_hint, Toast.LENGTH_LONG).show()
        }
    }
}
