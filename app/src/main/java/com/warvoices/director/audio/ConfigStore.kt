package com.warvoices.director.audio

import android.content.Context
import com.warvoices.director.engine.VoicesConfig
import kotlinx.serialization.json.Json

object ConfigStore {
    private const val PREFS_NAME = "war_voices_prefs"
    private const val KEY_CONFIG_JSON = "config_json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun load(context: Context): VoicesConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return VoicesConfig()
        return runCatching {
            json.decodeFromString(VoicesConfig.serializer(), raw).sanitized()
        }.getOrDefault(VoicesConfig())
    }

    fun save(context: Context, cfg: VoicesConfig) {
        val clean = cfg.sanitized()
        val raw = json.encodeToString(VoicesConfig.serializer(), clean)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG_JSON, raw)
            .apply()
    }
}
