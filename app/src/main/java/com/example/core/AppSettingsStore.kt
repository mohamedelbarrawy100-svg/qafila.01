package com.example.core

import android.content.Context
import android.content.SharedPreferences
import com.example.model.QafilahTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class AppThemeMode(val wireValue: String, val arabicLabel: String) {
    SYSTEM("system", "حسب النظام"),
    LIGHT("light", "الوضع الفاتح"),
    DARK("dark", "الوضع الداكن");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: SYSTEM
    }
}

enum class AppFontScale(
    val wireValue: String,
    val arabicLabel: String,
    val multiplier: Float
) {
    SMALL("small", "صغير", 0.88f),
    NORMAL("normal", "متوسط", 1.00f),
    LARGE("large", "كبير", 1.15f),
    EXTRA_LARGE("xlarge", "كبير جداً", 1.30f);

    fun stepSmaller(): AppFontScale = when (this) {
        SMALL -> SMALL
        NORMAL -> SMALL
        LARGE -> NORMAL
        EXTRA_LARGE -> LARGE
    }

    fun stepBigger(): AppFontScale = when (this) {
        SMALL -> NORMAL
        NORMAL -> LARGE
        LARGE -> EXTRA_LARGE
        EXTRA_LARGE -> EXTRA_LARGE
    }

    companion object {
        fun fromWire(value: String?): AppFontScale =
            entries.firstOrNull { it.wireValue == value } ?: NORMAL
    }
}

enum class AppColorPalette(
    val wireValue: String,
    val arabicLabel: String,
    val subtitle: String
) {
    HARAMAIN_EMERALD(
        wireValue = "haramain_emerald",
        arabicLabel = "زمرد الحرمين",
        subtitle = "الأخضر الداكن والبيج الدافئ (الافتراضي)"
    ),
    KAABA_GOLD(
        wireValue = "kaaba_gold",
        arabicLabel = "ذهب الكسوة",
        subtitle = "الأسود الوقور والذهبي المكي المعتق"
    ),
    MADINAH_TEAL(
        wireValue = "madinah_teal",
        arabicLabel = "فيروز المدينة",
        subtitle = "الأزرق المخضر الهادئ والمرمر الفاتح"
    ),
    SAFA_SANDSTONE(
        wireValue = "safa_sandstone",
        arabicLabel = "رمال الصفا",
        subtitle = "البني الحجري الدافئ والبيج الصحراوي"
    ),
    ROYAL_SAPPHIRE(
        wireValue = "royal_sapphire",
        arabicLabel = "ياقوت الحرم",
        subtitle = "الأزرق الملكي العميق مع لمسة ذهبية"
    ),
    OLIVE_SANCTUARY(
        wireValue = "olive_sanctuary",
        arabicLabel = "زيتون المشاعر",
        subtitle = "الأخضر الزيتوني الهادئ والكتان الطبيعي"
    );

    companion object {
        fun fromWire(value: String?): AppColorPalette =
            entries.firstOrNull { it.wireValue == value } ?: HARAMAIN_EMERALD
    }
}

data class AppSettings(
    val colorPalette: AppColorPalette = AppColorPalette.HARAMAIN_EMERALD,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontScale: AppFontScale = AppFontScale.NORMAL,
    val useArabicDigits: Boolean = true,
    val emergencySoundEnabled: Boolean = true,
    val emergencyVibrationEnabled: Boolean = true,
    val doseRemindersEnabled: Boolean = true,
    val supervisorAlertsEnabled: Boolean = true,
    val showFloatingVoiceFab: Boolean = true,
    val voiceAutoExecuteEdits: Boolean = false
)

object AppSettingsStore {
    private const val PREFS_NAME = "qafilah_app_settings"
    private const val KEY_COLOR_PALETTE = "color_palette"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_FONT_SCALE = "font_scale"
    private const val KEY_ARABIC_DIGITS = "arabic_digits"
    private const val KEY_EMERGENCY_SOUND = "emergency_sound"
    private const val KEY_EMERGENCY_VIBRATION = "emergency_vibration"
    private const val KEY_DOSE_REMINDERS = "dose_reminders"
    private const val KEY_SUPERVISOR_ALERTS = "supervisor_alerts"
    private const val KEY_VOICE_FAB = "show_voice_fab"
    private const val KEY_VOICE_AUTO_EDITS = "voice_auto_edits"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            val loaded = AppSettings(
                colorPalette = AppColorPalette.fromWire(sp.getString(KEY_COLOR_PALETTE, null)),
                themeMode = AppThemeMode.fromWire(sp.getString(KEY_THEME_MODE, null)),
                fontScale = AppFontScale.fromWire(sp.getString(KEY_FONT_SCALE, null)),
                useArabicDigits = sp.getBoolean(KEY_ARABIC_DIGITS, true),
                emergencySoundEnabled = sp.getBoolean(KEY_EMERGENCY_SOUND, true),
                emergencyVibrationEnabled = sp.getBoolean(KEY_EMERGENCY_VIBRATION, true),
                doseRemindersEnabled = sp.getBoolean(KEY_DOSE_REMINDERS, true),
                supervisorAlertsEnabled = sp.getBoolean(KEY_SUPERVISOR_ALERTS, true),
                showFloatingVoiceFab = sp.getBoolean(KEY_VOICE_FAB, true),
                voiceAutoExecuteEdits = sp.getBoolean(KEY_VOICE_AUTO_EDITS, false)
            )
            QafilahTime.useArabicDigits = loaded.useArabicDigits
            _settings.value = loaded
        }
    }

    fun current(): AppSettings = _settings.value

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        QafilahTime.useArabicDigits = next.useArabicDigits
        _settings.value = next
        prefs?.edit()?.apply {
            putString(KEY_COLOR_PALETTE, next.colorPalette.wireValue)
            putString(KEY_THEME_MODE, next.themeMode.wireValue)
            putString(KEY_FONT_SCALE, next.fontScale.wireValue)
            putBoolean(KEY_ARABIC_DIGITS, next.useArabicDigits)
            putBoolean(KEY_EMERGENCY_SOUND, next.emergencySoundEnabled)
            putBoolean(KEY_EMERGENCY_VIBRATION, next.emergencyVibrationEnabled)
            putBoolean(KEY_DOSE_REMINDERS, next.doseRemindersEnabled)
            putBoolean(KEY_SUPERVISOR_ALERTS, next.supervisorAlertsEnabled)
            putBoolean(KEY_VOICE_FAB, next.showFloatingVoiceFab)
            putBoolean(KEY_VOICE_AUTO_EDITS, next.voiceAutoExecuteEdits)
            apply()
        }
    }

    fun setColorPalette(palette: AppColorPalette) = update { it.copy(colorPalette = palette) }
    fun setThemeMode(mode: AppThemeMode) = update { it.copy(themeMode = mode) }
    fun setFontScale(scale: AppFontScale) = update { it.copy(fontScale = scale) }
    fun stepFontSmaller() = update { it.copy(fontScale = it.fontScale.stepSmaller()) }
    fun stepFontBigger() = update { it.copy(fontScale = it.fontScale.stepBigger()) }
    fun setUseArabicDigits(enabled: Boolean) = update { it.copy(useArabicDigits = enabled) }
    fun setEmergencySoundEnabled(enabled: Boolean) = update { it.copy(emergencySoundEnabled = enabled) }
    fun setEmergencyVibrationEnabled(enabled: Boolean) = update { it.copy(emergencyVibrationEnabled = enabled) }
    fun setDoseRemindersEnabled(enabled: Boolean) = update { it.copy(doseRemindersEnabled = enabled) }
    fun setSupervisorAlertsEnabled(enabled: Boolean) = update { it.copy(supervisorAlertsEnabled = enabled) }
    fun setShowFloatingVoiceFab(enabled: Boolean) = update { it.copy(showFloatingVoiceFab = enabled) }
    fun setVoiceAutoExecuteEdits(enabled: Boolean) = update { it.copy(voiceAutoExecuteEdits = enabled) }

    fun resetAppearance() = update {
        it.copy(
            colorPalette = AppColorPalette.HARAMAIN_EMERALD,
            themeMode = AppThemeMode.SYSTEM,
            fontScale = AppFontScale.NORMAL
        )
    }

    fun resetAllToDefaults() = update { AppSettings() }

    fun calculateCacheSizeBytes(context: Context): Long {
        val dir = context.cacheDir ?: return 0L
        return folderSize(dir)
    }

    fun clearLocalCache(context: Context): Long {
        val dir = context.cacheDir ?: return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += deleteCacheEntry(child)
        }
        return freed
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }

    private fun deleteCacheEntry(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) {
            val size = file.length()
            return if (file.delete()) size else 0L
        }
        var total = 0L
        file.listFiles()?.forEach { total += deleteCacheEntry(it) }
        file.delete()
        return total
    }
}
