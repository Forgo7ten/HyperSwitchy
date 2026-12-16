package com.lee.hyperswitchy

internal const val GOOGLE_PASSWORDS = "com.google.android.gms"
internal const val XIAOMI_PASSWORDS = "com.miui.contentcatcher"

// Settings can contain both flattened forms (pkg/pkg.Class and pkg/.Class).
// Keep the original strings for exact restoration, normalize only for comparison.
private fun components(raw: String): List<String> = raw.split(':')
    .filter { '/' in it }
    .map {
        val packageName = it.substringBefore('/')
        val className = it.substringAfter('/')
        if (className.startsWith('.')) "$packageName/$packageName$className" else it
    }.distinct()

data class ProviderSettings(val enabled: String, val primary: String, val autofill: String) {
    val active = components(enabled)
    val preferred = components(primary)
    val fillService = components(autofill).firstOrNull()

    fun values() = arrayOf(enabled, primary, autofill)

    fun select(id: String, xiaomi: String?, fill: String?): ProviderSettings {
        val services = listOf(id) + active + preferred
        return ProviderSettings(ordered(services, id, xiaomi), id, fill ?: autofill)
    }

    fun toggle(id: String, enable: Boolean, xiaomi: String?): ProviderSettings {
        require(id !in preferred && (enable || id != xiaomi))
        val services = if (enable) active + id else active - id
        return copy(enabled = ordered(services + preferred, preferred.firstOrNull(), xiaomi))
    }

    private fun ordered(ids: List<String>, first: String?, xiaomi: String?): String {
        // Only the primary field defines the preference. Keep non-primary Google
        // last in the serialized list and the Xiaomi compatibility entry enabled.
        return (ids + listOfNotNull(xiaomi)).distinct().sortedBy { id ->
            when {
                id == first -> 0
                id.substringBefore('/') == GOOGLE_PASSWORDS -> 3
                id == xiaomi -> 2
                else -> 1
            }
        }.joinToString(":")
    }
}
