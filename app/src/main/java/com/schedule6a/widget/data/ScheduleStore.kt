package com.schedule6a.widget.data

import android.content.Context
import com.schedule6a.widget.BuildConfig
import com.schedule6a.widget.logic.DevTestOverrides
import com.schedule6a.widget.model.BellSlot
import com.schedule6a.widget.model.GraphicsQuality
import com.schedule6a.widget.model.ScheduleData
import com.schedule6a.widget.model.WidgetAccentTheme
import com.schedule6a.widget.model.WidgetScale
import com.schedule6a.widget.model.WidgetStyleConfig
import org.json.JSONObject
import java.time.LocalDate

class ScheduleStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSchedule(): ScheduleData {
        val raw = prefs.getString(KEY_SCHEDULE_JSON, null) ?: return ScheduleData.defaultSchedule()
        val parsed = try {
            ScheduleData.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            ScheduleData.defaultSchedule()
        }
        // One-time migration for updated 4th lesson bell time (11:30-12:15 -> 11:35-12:20)
        if (!prefs.getBoolean(KEY_BELL_V2_MIGRATED, false)) {
            val updatedSlots = parsed.bellSlots.map { slot ->
                if (slot.lessonNumber == 4 && slot.start == "11:30" && slot.end == "12:15") {
                    BellSlot(4, "11:35", "12:20")
                } else {
                    slot
                }
            }
            val migrated = parsed.copy(bellSlots = updatedSlots)
            prefs.edit().putBoolean(KEY_BELL_V2_MIGRATED, true).apply()
            if (updatedSlots != parsed.bellSlots) {
                saveSchedule(migrated)
                return migrated
            }
        }
        return parsed
    }

    fun saveSchedule(data: ScheduleData) {
        // Prune expired substitutions older than 7 days so Firestore payload stays compact
        val cutoff = LocalDate.now().minusDays(7)
        val filteredSubs = data.substitutions.filterKeys { key ->
            try {
                !LocalDate.parse(key).isBefore(cutoff)
            } catch (_: Exception) {
                true
            }
        }
        val clean = data.copy(
            substitutions = filteredSubs,
            updatedAtMillis = System.currentTimeMillis()
        )
        prefs.edit()
            .putString(KEY_SCHEDULE_JSON, clean.toJson().toString())
            .apply()
    }

    fun getFirebaseProjectId(): String =
        prefs.getString(KEY_FIREBASE_PROJECT_ID, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.FIREBASE_PROJECT_ID

    fun getFirebaseWebApiKey(): String =
        prefs.getString(KEY_FIREBASE_WEB_API_KEY, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.FIREBASE_WEB_API_KEY

    fun saveFirebaseConfig(projectId: String, webApiKey: String) {
        prefs.edit()
            .putString(KEY_FIREBASE_PROJECT_ID, projectId.trim())
            .putString(KEY_FIREBASE_WEB_API_KEY, webApiKey.trim())
            .apply()
    }

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()

    fun saveGeminiApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
    }

    fun getAdminEmail(): String = prefs.getString(KEY_ADMIN_EMAIL, "").orEmpty()
    fun getAdminRefreshToken(): String = prefs.getString(KEY_ADMIN_REFRESH_TOKEN, "").orEmpty()
    fun getAdminIdToken(): String = prefs.getString(KEY_ADMIN_ID_TOKEN, "").orEmpty()
    fun getAdminUid(): String = prefs.getString(KEY_ADMIN_UID, "").orEmpty()

    fun saveAdminSession(email: String, uid: String, idToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_ADMIN_EMAIL, email.trim())
            .putString(KEY_ADMIN_UID, uid)
            .putString(KEY_ADMIN_ID_TOKEN, idToken)
            .putString(KEY_ADMIN_REFRESH_TOKEN, refreshToken)
            .apply()
    }

    fun clearAdminSession() {
        prefs.edit()
            .remove(KEY_ADMIN_UID)
            .remove(KEY_ADMIN_ID_TOKEN)
            .remove(KEY_ADMIN_REFRESH_TOKEN)
            .apply()
    }

    fun getAnonTokens(): Pair<String, String> =
        prefs.getString(KEY_ANON_ID_TOKEN, "").orEmpty() to
            prefs.getString(KEY_ANON_REFRESH_TOKEN, "").orEmpty()

    fun saveAnonTokens(idToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_ANON_ID_TOKEN, idToken)
            .putString(KEY_ANON_REFRESH_TOKEN, refreshToken)
            .apply()
    }

    fun getGraphicsQuality(): GraphicsQuality =
        GraphicsQuality.fromId(prefs.getString(KEY_GRAPHICS_QUALITY, GraphicsQuality.MEDIUM.id))

    fun saveGraphicsQuality(quality: GraphicsQuality) {
        prefs.edit().putString(KEY_GRAPHICS_QUALITY, quality.id).apply()
    }

    fun getWidgetStyleConfig(): WidgetStyleConfig = WidgetStyleConfig(
        graphicsQuality = getGraphicsQuality(),
        upcomingCount = prefs.getInt(KEY_STYLE_UPCOMING_COUNT, 3).coerceIn(0, 3),
        widgetScale = WidgetScale.fromId(prefs.getString(KEY_STYLE_SCALE, WidgetScale.NORMAL.id)),
        cornerRadiusDp = prefs.getInt(KEY_STYLE_CORNER_DP, 24).coerceIn(12, 34),
        glassAlphaPercent = prefs.getInt(KEY_STYLE_ALPHA_PCT, 78).coerceIn(35, 96),
        accentTheme = WidgetAccentTheme.fromId(prefs.getString(KEY_STYLE_ACCENT, WidgetAccentTheme.IOS_BLUE.id)),
        showClock = prefs.getBoolean(KEY_STYLE_SHOW_CLOCK, true),
        showRooms = prefs.getBoolean(KEY_STYLE_SHOW_ROOMS, true),
        showTimeBounds = prefs.getBoolean(KEY_STYLE_SHOW_BOUNDS, true),
        showClassBadge = prefs.getBoolean(KEY_STYLE_SHOW_CLASS, true),
        animatedLine = prefs.getBoolean(KEY_STYLE_ANIMATED_LINE, true)
    )

    fun saveWidgetStyleConfig(cfg: WidgetStyleConfig) {
        prefs.edit()
            .putString(KEY_GRAPHICS_QUALITY, cfg.graphicsQuality.id)
            .putInt(KEY_STYLE_UPCOMING_COUNT, cfg.upcomingCount.coerceIn(0, 3))
            .putString(KEY_STYLE_SCALE, cfg.widgetScale.id)
            .putInt(KEY_STYLE_CORNER_DP, cfg.cornerRadiusDp.coerceIn(12, 34))
            .putInt(KEY_STYLE_ALPHA_PCT, cfg.glassAlphaPercent.coerceIn(35, 96))
            .putString(KEY_STYLE_ACCENT, cfg.accentTheme.id)
            .putBoolean(KEY_STYLE_SHOW_CLOCK, cfg.showClock)
            .putBoolean(KEY_STYLE_SHOW_ROOMS, cfg.showRooms)
            .putBoolean(KEY_STYLE_SHOW_BOUNDS, cfg.showTimeBounds)
            .putBoolean(KEY_STYLE_SHOW_CLASS, cfg.showClassBadge)
            .putBoolean(KEY_STYLE_ANIMATED_LINE, cfg.animatedLine)
            .apply()
    }

    fun getDevTestOverrides(): DevTestOverrides = DevTestOverrides(
        enabled = prefs.getBoolean(KEY_DEV_SIM_ENABLED, false),
        forcedSubject = prefs.getString(KEY_DEV_SIM_SUBJECT, "Русский язык").orEmpty(),
        forcedMode = prefs.getString(KEY_DEV_SIM_MODE, "lesson").orEmpty(),
        enableSubjectHeaders = prefs.getBoolean(KEY_DEV_SUBJECT_HEADERS, true),
        enableAnimatedLine = prefs.getBoolean(KEY_DEV_ANIMATED_LINE, true)
    )

    fun saveDevTestOverrides(overrides: DevTestOverrides) {
        prefs.edit()
            .putBoolean(KEY_DEV_SIM_ENABLED, overrides.enabled)
            .putString(KEY_DEV_SIM_SUBJECT, overrides.forcedSubject)
            .putString(KEY_DEV_SIM_MODE, overrides.forcedMode)
            .putBoolean(KEY_DEV_SUBJECT_HEADERS, overrides.enableSubjectHeaders)
            .putBoolean(KEY_DEV_ANIMATED_LINE, overrides.enableAnimatedLine)
            .apply()
    }

    fun getLastSyncStatus(): String = prefs.getString(KEY_LAST_SYNC_STATUS, "Ещё не синхронизировано").orEmpty()
    fun getLastSyncTimeMillis(): Long = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)

    fun saveSyncMeta(status: String, timeMillis: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString(KEY_LAST_SYNC_STATUS, status)
            .putLong(KEY_LAST_SYNC_TIME, timeMillis)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "schedule_6a_prefs"
        private const val KEY_SCHEDULE_JSON = "schedule_json"
        private const val KEY_BELL_V2_MIGRATED = "bell_v2_migrated"
        private const val KEY_GRAPHICS_QUALITY = "graphics_quality"
        private const val KEY_STYLE_UPCOMING_COUNT = "style_upcoming_count"
        private const val KEY_STYLE_SCALE = "style_scale"
        private const val KEY_STYLE_CORNER_DP = "style_corner_dp"
        private const val KEY_STYLE_ALPHA_PCT = "style_alpha_pct"
        private const val KEY_STYLE_ACCENT = "style_accent"
        private const val KEY_STYLE_SHOW_CLOCK = "style_show_clock"
        private const val KEY_STYLE_SHOW_ROOMS = "style_show_rooms"
        private const val KEY_STYLE_SHOW_BOUNDS = "style_show_bounds"
        private const val KEY_STYLE_SHOW_CLASS = "style_show_class"
        private const val KEY_STYLE_ANIMATED_LINE = "style_animated_line"
        private const val KEY_DEV_SIM_ENABLED = "dev_sim_enabled"
        private const val KEY_DEV_SIM_SUBJECT = "dev_sim_subject"
        private const val KEY_DEV_SIM_MODE = "dev_sim_mode"
        private const val KEY_DEV_SUBJECT_HEADERS = "dev_subject_headers"
        private const val KEY_DEV_ANIMATED_LINE = "dev_animated_line"
        private const val KEY_FIREBASE_PROJECT_ID = "firebase_project_id"
        private const val KEY_FIREBASE_WEB_API_KEY = "firebase_web_api_key"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_ADMIN_EMAIL = "admin_email"
        private const val KEY_ADMIN_UID = "admin_uid"
        private const val KEY_ADMIN_ID_TOKEN = "admin_id_token"
        private const val KEY_ADMIN_REFRESH_TOKEN = "admin_refresh_token"
        private const val KEY_ANON_ID_TOKEN = "anon_id_token"
        private const val KEY_ANON_REFRESH_TOKEN = "anon_refresh_token"
        private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    }
}
