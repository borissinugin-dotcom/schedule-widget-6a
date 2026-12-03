package com.schedule6a.widget.sync

import com.schedule6a.widget.data.ScheduleStore
import com.schedule6a.widget.model.ScheduleData
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

data class AuthSession(
    val uid: String,
    val idToken: String,
    val refreshToken: String
)

class FirestoreSyncClient(
    private val store: ScheduleStore
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun isConfigured(): Boolean =
        store.getFirebaseProjectId().isNotBlank() && store.getFirebaseWebApiKey().isNotBlank()

    fun signInAdmin(email: String, password: String): Result<AuthSession> = runCatching {
        val apiKey = store.getFirebaseWebApiKey()
        require(apiKey.isNotBlank()) { "Сначала укажите Firebase Web API Key" }

        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }
        val req = Request.Builder()
            .url("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        val respObj = executeJson(req)
        val session = AuthSession(
            uid = respObj.getString("localId"),
            idToken = respObj.getString("idToken"),
            refreshToken = respObj.getString("refreshToken")
        )
        store.saveAdminSession(email, session.uid, session.idToken, session.refreshToken)
        session
    }

    fun fetchLatestSchedule(): Result<ScheduleData> = runCatching {
        val projectId = store.getFirebaseProjectId()
        val apiKey = store.getFirebaseWebApiKey()
        require(projectId.isNotBlank() && apiKey.isNotBlank()) {
            "Firebase ещё не подключён"
        }

        val idToken = getReaderIdToken(apiKey)
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/schedules/6a"

        var resp = executeFirestoreGet(url, idToken)
        if (resp.first == 401) {
            val freshToken = refreshOrCreateAnonToken(apiKey, forceNew = true)
            resp = executeFirestoreGet(url, freshToken)
        }

        if (resp.first == 404) {
            store.saveSyncMeta("В базе пока пусто (документ 6a не опубликован)")
            return@runCatching store.loadSchedule()
        }

        if (resp.first !in 200..299) {
            error("Ошибка Firestore (${resp.first}): ${resp.second.take(180)}")
        }

        val doc = JSONObject(resp.second)
        val fields = doc.getJSONObject("fields")
        val className = fields.optJSONObject("className")?.optString("stringValue", "6А") ?: "6А"
        val bellOffset = fields.optJSONObject("bellOffsetMinutes")
            ?.optString("integerValue", "2")?.toIntOrNull() ?: 2
        val payloadJson = fields.getJSONObject("payloadJson").getString("stringValue")
        val updatedIso = fields.optJSONObject("updatedAt")?.optString("timestampValue", "")
        val updatedMillis = runCatching {
            if (updatedIso.isNullOrBlank()) System.currentTimeMillis() else Instant.parse(updatedIso).toEpochMilli()
        }.getOrDefault(System.currentTimeMillis())

        val parsed = ScheduleData.fromPayloadAndMeta(
            className = className,
            bellOffsetMinutes = bellOffset,
            payloadJson = payloadJson,
            updatedAtMillis = updatedMillis
        )
        store.saveSchedule(parsed)
        store.saveSyncMeta("Синхронизировано")
        parsed
    }

    fun publishSchedule(schedule: ScheduleData): Result<Unit> = runCatching {
        val projectId = store.getFirebaseProjectId()
        val apiKey = store.getFirebaseWebApiKey()
        require(projectId.isNotBlank() && apiKey.isNotBlank()) {
            "Укажите Firebase Project ID и Web API Key"
        }

        val refreshToken = store.getAdminRefreshToken()
        require(refreshToken.isNotBlank()) { "Войдите в аккаунт администратора в настройках" }

        val refreshed = refreshToken(apiKey, refreshToken)
        val uid = refreshed.first
        val idToken = refreshed.second
        store.saveAdminSession(store.getAdminEmail(), uid, idToken, refreshed.third)

        val payloadStr = schedule.toPayloadJsonString()
        require(payloadStr.length <= 32768) { "Слишком большой объём расписания (>32 КБ)" }

        val docPath = "projects/$projectId/databases/(default)/documents/schedules/6a"
        val commitBody = JSONObject().apply {
            put("writes", JSONArray().apply {
                put(JSONObject().apply {
                    put("update", JSONObject().apply {
                        put("name", docPath)
                        put("fields", JSONObject().apply {
                            put("className", JSONObject().put("stringValue", schedule.className.take(16)))
                            put("bellOffsetMinutes", JSONObject().put("integerValue", schedule.bellOffsetMinutes.coerceIn(-30, 30).toString()))
                            put("payloadJson", JSONObject().put("stringValue", payloadStr))
                            put("schemaVersion", JSONObject().put("integerValue", "1"))
                            put("updatedBy", JSONObject().put("stringValue", uid))
                        })
                    })
                    put("updateTransforms", JSONArray().apply {
                        put(JSONObject().apply {
                            put("fieldPath", "updatedAt")
                            put("setToServerValue", "REQUEST_TIME")
                        })
                    })
                })
            })
        }

        val req = Request.Builder()
            .url("https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents:commit")
            .header("Authorization", "Bearer $idToken")
            .post(commitBody.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("Ошибка публикации (${response.code}): ${raw.take(220)}")
            }
        }
        store.saveSyncMeta("Опубликовано в Firestore")
    }

    private fun getReaderIdToken(apiKey: String): String {
        val adminRefresh = store.getAdminRefreshToken()
        if (adminRefresh.isNotBlank()) {
            runCatching {
                val (uid, idTok, newRef) = refreshToken(apiKey, adminRefresh)
                store.saveAdminSession(store.getAdminEmail(), uid, idTok, newRef)
                return idTok
            }
        }
        val (cachedId, cachedRefresh) = store.getAnonTokens()
        if (cachedRefresh.isNotBlank()) {
            runCatching {
                val (_, idTok, newRef) = refreshToken(apiKey, cachedRefresh)
                store.saveAnonTokens(idTok, newRef)
                return idTok
            }
        }
        if (cachedId.isNotBlank()) return cachedId
        return refreshOrCreateAnonToken(apiKey, forceNew = true)
    }

    private fun refreshOrCreateAnonToken(apiKey: String, forceNew: Boolean): String {
        val (_, cachedRefresh) = store.getAnonTokens()
        if (!forceNew && cachedRefresh.isNotBlank()) {
            runCatching {
                val (_, idTok, newRef) = refreshToken(apiKey, cachedRefresh)
                store.saveAnonTokens(idTok, newRef)
                return idTok
            }
        }
        val req = Request.Builder()
            .url("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey")
            .post(JSONObject().put("returnSecureToken", true).toString().toRequestBody(jsonMedia))
            .build()
        val resp = executeJson(req)
        val idTok = resp.getString("idToken")
        val refTok = resp.getString("refreshToken")
        store.saveAnonTokens(idTok, refTok)
        return idTok
    }

    private fun refreshToken(apiKey: String, refreshToken: String): Triple<String, String, String> {
        val body = JSONObject().apply {
            put("grant_type", "refresh_token")
            put("refresh_token", refreshToken)
        }
        val req = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=$apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val resp = executeJson(req)
        return Triple(
            resp.getString("user_id"),
            resp.getString("id_token"),
            resp.getString("refresh_token")
        )
    }

    private fun executeFirestoreGet(url: String, bearerToken: String): Pair<Int, String> {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $bearerToken")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            resp.code to (resp.body?.string().orEmpty())
        }
    }

    private fun executeJson(req: Request): JSONObject {
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull() ?: raw.take(180)
                error("Firebase Auth (${resp.code}): $msg")
            }
            return JSONObject(raw)
        }
    }
}
