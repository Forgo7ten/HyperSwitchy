package com.lee.hyperswitchy

import android.content.ComponentName
import androidx.annotation.Keep
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

const val POWER_KEY = "long_press_power_key"
const val FOLLOW = "launch_google_search"
const val XIAOAI = "launch_voice_assistant"
const val MENU = "none"
const val XIAOAI_PACKAGE = "com.miui.voiceassist"

private const val ROLE = "android.app.role.ASSISTANT"
private const val BACKGROUND_POPUP = "10021"
private const val MILLET_PROP = "persist.sys.powmillet.enable"
private const val NO_RESTRICT_KEY = "MILLET_NO_RESTRICT_APP"

// Shizuku creates this Binder in a separate process. Keep the IPC surface specific
// to the assistant and power-key settings, without accepting arbitrary commands.
@Keep
class AssistantControl : IAssistantControl.Stub() {
    private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+")
    private val user = runTool("am", "get-current-user").toInt().toString()

    private fun runTool(vararg arguments: String): String {
        val process = ProcessBuilder(*arguments).redirectErrorStream(true).start()
        if (!process.waitFor(8, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            error("Timed out: " + arguments.first())
        }
        val output = process.inputStream.bufferedReader().use { it.readText().trim() }
        check(process.exitValue() == 0 && !output.startsWith("Error") &&
            !output.contains("Exception")) { output.take(240).ifBlank { arguments.first() } }
        return output
    }

    override fun isHyperOS() = runTool("getprop", "ro.mi.os.version.name").isNotEmpty() ||
        runTool("getprop", "ro.miui.ui.version.name").isNotEmpty()

    override fun readPower() = runTool("settings", "--user", user, "get", "system", POWER_KEY)

    override fun setPower(action: String) {
        require(action.matches(Regex("[a-zA-Z0-9_]+")))
        if (action == "null") {
            runTool("settings", "--user", user, "delete", "system", POWER_KEY)
        } else {
            runTool("settings", "--user", user, "put", "system", POWER_KEY, action)
        }
    }

    override fun readAssistant(): String {
        val holder = runTool("cmd", "role", "get-role-holders", "--user", user, ROLE)
        check(holder.isEmpty() || holder.matches(packagePattern)) { holder.take(120) }
        return holder
    }

    override fun setAssistant(packageName: String) {
        if (packageName.isEmpty()) {
            runTool("cmd", "role", "clear-role-holders", "--user", user, ROLE)
        } else {
            require(packageName.matches(packagePattern))
            runTool("cmd", "role", "add-role-holder", "--user", user, ROLE, packageName)
        }
    }

    override fun popupMode(packageName: String): String {
        require(packageName.matches(packagePattern))
        val output = runTool("cmd", "appops", "get", "--user", user, packageName, BACKGROUND_POPUP)
        return parsePopupMode(output)
    }

    override fun allowPopup(packageName: String) {
        require(packageName.isNotEmpty() && packageName == readAssistant())
        runTool("cmd", "appops", "set", "--user", user, packageName, BACKGROUND_POPUP, "allow")
    }

    override fun batteryMode(packageName: String): String {
        require(packageName.matches(packagePattern))
        if (runTool("getprop", MILLET_PROP) != "true") return "unknown"
        val output = runTool("settings", "--user", user, "get", "system", NO_RESTRICT_KEY)
        return parseBatteryMode(output, packageName)
    }

    private val providerKeys = listOf("credential_service", "credential_service_primary", "autofill_service")

    override fun readProviders(): Array<String> = providerKeys.map { key ->
        runTool("settings", "--user", user, "get", "secure", key)
    }.toTypedArray()

    private fun putProvider(index: Int, value: String) {
        val key = providerKeys[index]
        if (value == "null") {
            runTool("settings", "--user", user, "delete", "secure", key)
        } else {
            runTool("settings", "--user", user, "put", "secure", key, value)
        }
    }

    @Synchronized
    override fun writeProviders(expected: Array<String>, selected: Array<String>) {
        require(selected.size == providerKeys.size)
        selected.forEachIndexed { index, value ->
            if (value != "null" && value.isNotEmpty()) {
                val entries = value.split(':')
                require(index != 2 || entries.size == 1)
                require(entries.all { ComponentName.unflattenFromString(it) != null })
            }
        }
        check(readProviders().contentEquals(expected)) { "PROVIDERS_CHANGED" }
        val changes = providerKeys.indices.filter { selected[it] != expected[it] }
        try {
            changes.forEach { putProvider(it, selected[it]) }
            check(readProviders().contentEquals(selected)) { "PROVIDERS_REJECTED" }
        } catch (failure: Exception) {
            // SettingsProvider has no atomic write across these three fields.
            val current = readProviders()
            for (index in changes.asReversed()) {
                if (current[index] == selected[index]) putProvider(index, expected[index])
            }
            throw failure
        }
    }

    override fun destroy() = exitProcess(0)
}

internal fun parsePopupMode(output: String): String {
    if (output.startsWith("No operations")) return "default"
    val entry = Regex("""(?:MIUIOP\(10021\)|10021|[A-Z_]+):\s*(\w+)""")
    return entry.find(output)?.groupValues?.get(1).orEmpty()
}

internal fun parseBatteryMode(output: String, packageName: String): String {
    if (output.isBlank() || output == "null") return "restricted"
    val entries = output.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    return if (packageName in entries) "unrestricted" else "restricted"
}
