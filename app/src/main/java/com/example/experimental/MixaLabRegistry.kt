package com.example.experimental

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Compile-time build channel descriptor separating the stable Mixa APK
 * from the side-by-side experimental Mixa Lab APK.
 */
object MixaBuildChannel {
    val isExperimental: Boolean
        get() = BuildConfig.IS_EXPERIMENTAL

    val channelName: String
        get() = BuildConfig.BUILD_CHANNEL

    val packageId: String
        get() = BuildConfig.APPLICATION_ID

    val versionDisplay: String
        get() = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
}

enum class LabExperimentStatus(val label: String) {
    PROTOTYPE("Prototype"),
    TESTING("Testing"),
    READY_TO_MIGRATE("Ready to Migrate")
}

data class LabExperimentSpec(
    val id: String,
    val title: String,
    val description: String,
    val status: LabExperimentStatus = LabExperimentStatus.PROTOTYPE,
    val defaultEnabled: Boolean = true
)

/**
 * Central feature-flag registry for experimental features built in Mixa Lab.
 *
 * Isolation guarantee:
 * - On stable builds (`BuildConfig.IS_EXPERIMENTAL == false`), [isEnabled] always returns `false`,
 *   ensuring in-progress experiments never leak into the original Mixa app.
 * - On experimental builds (`Mixa Lab`), experiments default to [LabExperimentSpec.defaultEnabled]
 *   and can be toggled live from Settings -> Mixa Lab before migrating them to core Mixa.
 */
object MixaLabRegistry {
    private const val PREFS_NAME = "mixa_lab_experiments"

    /**
     * Register upcoming experimental feature specs here while iterating in Mixa Lab.
     * Once a feature is nailed and migrated to core Mixa, remove its gate from here.
     */
    val experiments: List<LabExperimentSpec> = emptyList()

    private val _enabledMap = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val enabledMap: StateFlow<Map<String, Boolean>> = _enabledMap.asStateFlow()

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized || !MixaBuildChannel.isExperimental) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val resolved = experiments.associate { spec ->
                spec.id to prefs.getBoolean(spec.id, spec.defaultEnabled)
            }
            _enabledMap.value = resolved
            initialized = true
        }
    }

    fun isEnabled(experimentId: String): Boolean {
        if (!MixaBuildChannel.isExperimental) return false
        val current = _enabledMap.value[experimentId]
        if (current != null) return current
        return experiments.firstOrNull { it.id == experimentId }?.defaultEnabled ?: false
    }

    fun setEnabled(context: Context, experimentId: String, enabled: Boolean) {
        if (!MixaBuildChannel.isExperimental) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(experimentId, enabled).apply()
        _enabledMap.update { map -> map + (experimentId to enabled) }
    }
}
