package com.h3peq.app.data

import android.content.Context
import com.h3peq.app.model.BuiltInPresets
import com.h3peq.app.model.EqBand
import com.h3peq.app.model.EqPreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class AppSettings(
    val deviceMac: String = BuiltInPresets.DEFAULT_MAC,
    val deviceName: String = "SOUNDPEATS H3",
    val rfcommChannel: Int = BuiltInPresets.DEFAULT_CHANNEL,
    val preferDirectChannel: Boolean = false
)

data class WorkingDraft(
    val selectedPresetId: String,
    val masterGainDb: Double,
    val bands: List<EqBand>
)

class PresetRepository(context: Context) {
    private val prefs = context.getSharedPreferences("h3_peq_prefs", Context.MODE_PRIVATE)
    private val userPresetsFile = File(context.filesDir, "user_presets_v1.json")

    fun loadAllPresets(): List<EqPreset> {
        return BuiltInPresets.all + loadUserPresets()
    }

    fun loadUserPresets(): List<EqPreset> {
        if (!userPresetsFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(userPresetsFile.readText(Charsets.UTF_8))
            val list = mutableListOf<EqPreset>()
            for (i in 0 until arr.length()) {
                parsePreset(arr.getJSONObject(i), isBuiltIn = false)?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveUserPresets(presets: List<EqPreset>) {
        val arr = JSONArray()
        presets.filter { !it.isBuiltIn }.forEach { preset ->
            arr.put(serializePreset(preset))
        }
        userPresetsFile.writeText(arr.toString(2), Charsets.UTF_8)
    }

    fun loadSettings(): AppSettings {
        return AppSettings(
            deviceMac = prefs.getString("device_mac", BuiltInPresets.DEFAULT_MAC)
                ?: BuiltInPresets.DEFAULT_MAC,
            deviceName = prefs.getString("device_name", "SOUNDPEATS H3") ?: "SOUNDPEATS H3",
            rfcommChannel = prefs.getInt("rfcomm_channel", BuiltInPresets.DEFAULT_CHANNEL),
            preferDirectChannel = prefs.getBoolean("prefer_direct_channel", false)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString("device_mac", settings.deviceMac)
            .putString("device_name", settings.deviceName)
            .putInt("rfcomm_channel", settings.rfcommChannel)
            .putBoolean("prefer_direct_channel", settings.preferDirectChannel)
            .apply()
    }

    fun loadDraft(): WorkingDraft? = loadDraftByKey("working_draft_json")

    fun saveDraft(draft: WorkingDraft) = saveDraftByKey("working_draft_json", draft)

    fun loadLastSentToDsp(): WorkingDraft? = loadDraftByKey("last_sent_dsp_json")

    fun saveLastSentToDsp(draft: WorkingDraft) = saveDraftByKey("last_sent_dsp_json", draft)

    private fun loadDraftByKey(key: String): WorkingDraft? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val presetId = obj.optString("selectedPresetId", BuiltInPresets.tiltedDfCustom.id)
            val mg = obj.optDouble("masterGainDb", -2.5)
            val bandsArr = obj.getJSONArray("bands")
            val bands = mutableListOf<EqBand>()
            for (i in 0 until bandsArr.length()) {
                val b = bandsArr.getJSONObject(i)
                bands.add(
                    EqBand(
                        fcHz = b.getDouble("fc"),
                        gainDb = b.getDouble("g"),
                        q = b.getDouble("q")
                    ).normalized()
                )
            }
            if (bands.size != 10) return null
            WorkingDraft(presetId, mg, bands)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveDraftByKey(key: String, draft: WorkingDraft) {
        val obj = JSONObject().apply {
            put("selectedPresetId", draft.selectedPresetId)
            put("masterGainDb", draft.masterGainDb)
            val bandsArr = JSONArray()
            draft.bands.take(10).forEach { b ->
                bandsArr.put(
                    JSONObject().apply {
                        put("fc", b.fcHz)
                        put("g", b.gainDb)
                        put("q", b.q)
                    }
                )
            }
            put("bands", bandsArr)
        }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    private fun serializePreset(p: EqPreset): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("masterGainDb", p.masterGainDb)
        val arr = JSONArray()
        p.bands.take(10).forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("fc", b.fcHz)
                    put("g", b.gainDb)
                    put("q", b.q)
                }
            )
        }
        put("bands", arr)
    }

    private fun parsePreset(obj: JSONObject, isBuiltIn: Boolean): EqPreset? {
        return try {
            val arr = obj.getJSONArray("bands")
            val bands = mutableListOf<EqBand>()
            for (i in 0 until arr.length()) {
                val b = arr.getJSONObject(i)
                bands.add(EqBand(b.getDouble("fc"), b.getDouble("g"), b.getDouble("q")))
            }
            EqPreset(
                id = obj.getString("id"),
                name = obj.getString("name"),
                masterGainDb = obj.getDouble("masterGainDb"),
                bands = bands,
                isBuiltIn = isBuiltIn
            ).normalized()
        } catch (_: Exception) {
            null
        }
    }
}
