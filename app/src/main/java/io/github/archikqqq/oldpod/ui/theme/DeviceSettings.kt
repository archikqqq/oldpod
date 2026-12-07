package io.github.archikqqq.oldpod.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class Matte(val label: String, val color: Color) {
    WHITE("White", Color(0xFFF4F5F8)),
    BLACK("Black", Color(0xFF202024)),
    GRAY("Gray", Color(0xFFB9BCC3)),
    SILVER("Silver", Color(0xFFD5D8DE)),
    RED("Red", Color(0xFFB3262E)),
    BLUE("Blue", Color(0xFF2F66B5)),
    PURPLE("Purple", Color(0xFF6E4C9E)),
    ORANGE("Orange", Color(0xFFE0762B)),
    YELLOW("Yellow", Color(0xFFE8C53A)),
    GREEN("Green", Color(0xFF4E9A51)),
    PINK("Pink", Color(0xFFE27BA0));

    val ink: Color get() {
        val light = Color(0xFFEAEAEF)
        val dark = Color(0xFF242428)
        val brightness = color.luminance() + .05f
        return if ((light.luminance() + .05f) / brightness > brightness / (dark.luminance() + .05f)) light else dark
    }
}

enum class MaterialPart(val label: String, val initial: Matte) {
    BODY("Body", Matte.WHITE),
    WHEEL("Wheel", Matte.GRAY),
    CENTER("Center Button", Matte.WHITE);

    val key = stringPreferencesKey("material_${name.lowercase()}")
}

enum class Feedback(val label: String) {
    SOUND("Click Sound"), HAPTIC("Haptics");

    val key = booleanPreferencesKey("feedback_${name.lowercase()}")
}

private val Context.settingsStore by preferencesDataStore("oldpod")
private fun ratingKey(trackId: String) = intPreferencesKey("rating_$trackId")

class DeviceSettings(context: Context) {
    private val store = context.applicationContext.settingsStore
    private val preferences = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }
    val device = preferences.map { settings ->
        DeviceStyle(
            materials = MaterialPart.entries.associateWith { part ->
                Matte.entries.firstOrNull { it.name == settings[part.key] } ?: part.initial
            },
            feedback = Feedback.entries.associateWith { settings[it.key] ?: true },
        )
    }

    val ratings = preferences.map { settings ->
        settings.asMap().mapNotNull { (key, value) ->
            if (key.name.startsWith("rating_") && value is Int) {
                key.name.removePrefix("rating_") to value
            } else null
        }.toMap()
    }

    suspend fun resetAppearance() {
        store.edit { values ->
            MaterialPart.entries.forEach { values.remove(it.key) }
            Feedback.entries.forEach { values.remove(it.key) }
        }
    }

    suspend fun setMaterial(part: MaterialPart, matte: Matte) {
        store.edit { it[part.key] = matte.name }
    }

    suspend fun setFeedback(feedback: Feedback, enabled: Boolean) {
        store.edit { it[feedback.key] = enabled }
    }

    suspend fun changeRating(trackId: String, legacyId: String?, delta: Int) {
        val key = ratingKey(trackId)
        store.edit { values ->
            val previous = values[key] ?: legacyId?.let { values[ratingKey(it)] } ?: 0
            values[key] = (previous + delta).coerceIn(0, 5)
        }
    }
}

data class DeviceStyle(
    val materials: Map<MaterialPart, Matte> = emptyMap(),
    val feedback: Map<Feedback, Boolean> = emptyMap(),
) {
    operator fun get(part: MaterialPart) = materials[part] ?: part.initial
    operator fun get(kind: Feedback) = feedback[kind] ?: true
}
