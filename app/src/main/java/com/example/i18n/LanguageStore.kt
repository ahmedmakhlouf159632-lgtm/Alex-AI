package com.example.i18n

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.prefsDataStore by preferencesDataStore(name = "reverse_gap_prefs")

class LanguageStore(private val context: Context) {
    private val keyLang = stringPreferencesKey("preferred_language")
    private val keyGoalMinutes = intPreferencesKey("daily_goal_minutes")

    val languageFlow: Flow<AppLanguage> = context.prefsDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            AppLanguage.fromCode(prefs[keyLang])
        }

    val dailyGoalFlow: Flow<Int> = context.prefsDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            prefs[keyGoalMinutes] ?: 10
        }

    suspend fun setLanguage(language: AppLanguage) {
        context.prefsDataStore.edit { prefs ->
            prefs[keyLang] = language.code
        }
    }

    suspend fun setDailyGoal(minutes: Int) {
        context.prefsDataStore.edit { prefs ->
            prefs[keyGoalMinutes] = minutes.coerceIn(5, 60)
        }
    }
}
