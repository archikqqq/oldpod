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
    WHITE("Белый", Color(0xFFECE9E2)),
    BLACK("Чёрный", Color(0xFF202024)),
    GRAY("Серый", Color(0xFF8E9094)),
    SILVER("Серебристый", Color(0xFFC6C8CC)),
    RED("Красный", Color(0xFFC62828)),
    BLUE("Синий", Color(0xFF245A96)),
    PURPLE("Фиолетовый", Color(0xFF583978)),
    ORANGE("Оранжевый", Color(0xFFD85A24)),
    YELLOW("Жёлтый", Color(0xFFDFB12A)),
    GREEN("Зелёный", Color(0xFF3D6A47)),
    PINK("Розовый", Color(0xFFD4688A));

    val ink get() = if (color.luminance() < 0.18f) Color(0xFFEAEAEF) else Color(0xFF242428)
}

enum class MaterialPart(val label: String, val initial: Matte) {
    BODY("Корпус", Matte.WHITE),
    WHEEL("Колёсико", Matte.GRAY),
    CENTER("Центральная кнопка", Matte.WHITE);

    val key = stringPreferencesKey("material_${name.lowercase()}")
}

enum class Feedback(val label: String) {
    SOUND("Звук щелчка"), HAPTIC("Виброотклик");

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

    fun rating(trackId: String) = preferences.map { it[ratingKey(trackId)] ?: 0 }

    suspend fun setMaterial(part: MaterialPart, matte: Matte) {
        store.edit { it[part.key] = matte.name }
    }

    suspend fun setFeedback(feedback: Feedback, enabled: Boolean) {
        store.edit { it[feedback.key] = enabled }
    }

    suspend fun changeRating(trackId: String, delta: Int) {
        val key = ratingKey(trackId)
        store.edit { it[key] = ((it[key] ?: 0) + delta).coerceIn(1, 5) }
    }
}

data class DeviceStyle(
    val materials: Map<MaterialPart, Matte> = emptyMap(),
    val feedback: Map<Feedback, Boolean> = emptyMap(),
) {
    operator fun get(part: MaterialPart) = materials[part] ?: part.initial
    operator fun get(kind: Feedback) = feedback[kind] ?: true
}
