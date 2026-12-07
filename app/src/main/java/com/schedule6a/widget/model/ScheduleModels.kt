package com.schedule6a.widget.model

import org.json.JSONArray
import org.json.JSONObject

enum class GraphicsQuality(
    val id: String,
    val title: String,
    val shortDesc: String
) {
    LOW("low", "Простая", "Для слабых телефонов, без эффектов"),
    MEDIUM("medium", "Стекло", "Блики, полупрозрачность, Live Activities"),
    LIQUID_GLASS("liquid", "Liquid Glass", "Эффект жидкого стекла HyperOS 3");

    companion object {
        fun fromId(id: String?): GraphicsQuality =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class WidgetScale(
    val id: String,
    val title: String,
    val factor: Float,
    val padDp: Int
) {
    COMPACT("compact", "Мелкий", 0.88f, 10),
    NORMAL("normal", "Обычный", 1.0f, 13),
    LARGE("large", "Крупный", 1.14f, 16);

    companion object {
        fun fromId(id: String?): WidgetScale =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class WidgetAccentTheme(
    val id: String,
    val title: String,
    val primaryArgb: Int,
    val lightArgb: Int
) {
    IOS_BLUE("blue", "Синий", 0xFF0A84FF.toInt(), 0xFF5AC8FA.toInt()),
    MINT("mint", "Мята", 0xFF30D158.toInt(), 0xFF64E887.toInt()),
    VIOLET("violet", "Фиолет", 0xFFBF5AF2.toInt(), 0xFFDA8FFF.toInt()),
    AMBER("amber", "Янтарь", 0xFFFF9F0A.toInt(), 0xFFFFD60A.toInt()),
    PINK("pink", "Малина", 0xFFFF375F.toInt(), 0xFFFF6482.toInt());

    companion object {
        fun fromId(id: String?): WidgetAccentTheme =
            entries.firstOrNull { it.id == id } ?: IOS_BLUE
    }
}

data class WidgetStyleConfig(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val upcomingCount: Int = 3,
    val widgetScale: WidgetScale = WidgetScale.NORMAL,
    val cornerRadiusDp: Int = 24,
    val glassAlphaPercent: Int = 78,
    val accentTheme: WidgetAccentTheme = WidgetAccentTheme.IOS_BLUE,
    val showClock: Boolean = true,
    val showRooms: Boolean = true,
    val showTimeBounds: Boolean = true,
    val showClassBadge: Boolean = true,
    val animatedLine: Boolean = true
)

data class BellSlot(
    val lessonNumber: Int,
    val start: String, // "HH:mm"
    val end: String    // "HH:mm"
)

data class LessonEntry(
    val lessonNumber: Int,
    val subject: String,
    val room: String = ""
)

data class SubstitutionItem(
    val lessonNumber: Int,
    val subject: String = "",
    val room: String = "",
    val cancelled: Boolean = false
)

data class DaySubstitutions(
    val targetDate: String, // ISO yyyy-MM-dd
    val note: String = "",
    val overrides: List<SubstitutionItem> = emptyList()
)

data class ScheduleData(
    val className: String = "6А",
    val bellOffsetMinutes: Int = 2,
    val bellSlots: List<BellSlot> = defaultBellSlots(),
    val days: Map<Int, List<LessonEntry>> = emptyMap(), // DayOfWeek 1..6
    val substitutions: Map<String, DaySubstitutions> = emptyMap(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("className", className)
        put("bellOffsetMinutes", bellOffsetMinutes)
        put("updatedAtMillis", updatedAtMillis)
        put("bellSlots", JSONArray().apply {
            bellSlots.sortedBy { it.lessonNumber }.forEach { slot ->
                put(JSONObject().apply {
                    put("lessonNumber", slot.lessonNumber)
                    put("start", slot.start)
                    put("end", slot.end)
                })
            }
        })
        put("days", JSONObject().apply {
            days.entries.sortedBy { it.key }.forEach { (dayNum, list) ->
                put(dayNum.toString(), JSONArray().apply {
                    list.sortedBy { it.lessonNumber }.forEach { l ->
                        put(JSONObject().apply {
                            put("lessonNumber", l.lessonNumber)
                            put("subject", l.subject)
                            put("room", l.room)
                        })
                    }
                })
            }
        })
        put("substitutions", JSONObject().apply {
            substitutions.entries.sortedBy { it.key }.forEach { (dateKey, daySub) ->
                put(dateKey, JSONObject().apply {
                    put("targetDate", daySub.targetDate)
                    put("note", daySub.note)
                    put("overrides", JSONArray().apply {
                        daySub.overrides.sortedBy { it.lessonNumber }.forEach { item ->
                            put(JSONObject().apply {
                                put("lessonNumber", item.lessonNumber)
                                put("subject", item.subject)
                                put("room", item.room)
                                put("cancelled", item.cancelled)
                            })
                        }
                    })
                })
            }
        })
    }

    fun toPayloadJsonString(): String = JSONObject().apply {
        put("bellSlots", toJson().getJSONArray("bellSlots"))
        put("days", toJson().getJSONObject("days"))
        put("substitutions", toJson().getJSONObject("substitutions"))
    }.toString()

    companion object {
        fun defaultBellSlots(): List<BellSlot> = listOf(
            BellSlot(1, "08:30", "09:15"),
            BellSlot(2, "09:30", "10:15"),
            BellSlot(3, "10:30", "11:15"),
            BellSlot(4, "11:35", "12:20"),
            BellSlot(5, "12:35", "13:20"),
            BellSlot(6, "13:40", "14:25"),
            BellSlot(7, "14:35", "15:20")
        )

        fun defaultSchedule(): ScheduleData = ScheduleData(
            className = "6А",
            bellOffsetMinutes = 2,
            bellSlots = defaultBellSlots(),
            days = emptyMap(),
            substitutions = emptyMap()
        )

        fun demoSchedule(): ScheduleData = ScheduleData(
            className = "6А",
            bellOffsetMinutes = 2,
            bellSlots = defaultBellSlots(),
            days = mapOf(
                1 to listOf(
                    LessonEntry(1, "Математика", "204"),
                    LessonEntry(2, "Русский язык", "108"),
                    LessonEntry(3, "Литература", "108"),
                    LessonEntry(4, "История", "305"),
                    LessonEntry(5, "Английский язык", "212"),
                    LessonEntry(6, "Физкультура", "Спортзал")
                ),
                2 to listOf(
                    LessonEntry(1, "Русский язык", "108"),
                    LessonEntry(2, "Математика", "204"),
                    LessonEntry(3, "Биология", "310"),
                    LessonEntry(4, "География", "302"),
                    LessonEntry(5, "Информатика", "115"),
                    LessonEntry(6, "ИЗО", "101")
                ),
                3 to listOf(
                    LessonEntry(1, "Математика", "204"),
                    LessonEntry(2, "Английский язык", "212"),
                    LessonEntry(3, "Русский язык", "108"),
                    LessonEntry(4, "Обществознание", "305"),
                    LessonEntry(5, "Технология", "103"),
                    LessonEntry(6, "Литература", "108")
                ),
                4 to listOf(
                    LessonEntry(1, "История", "305"),
                    LessonEntry(2, "Математика", "204"),
                    LessonEntry(3, "Русский язык", "108"),
                    LessonEntry(4, "Биология", "310"),
                    LessonEntry(5, "Физкультура", "Спортзал"),
                    LessonEntry(6, "Музыка", "201")
                ),
                5 to listOf(
                    LessonEntry(1, "Английский язык", "212"),
                    LessonEntry(2, "Математика", "204"),
                    LessonEntry(3, "География", "302"),
                    LessonEntry(4, "Русский язык", "108"),
                    LessonEntry(5, "Литература", "108"),
                    LessonEntry(6, "ОДНКНР", "305")
                ),
                6 to listOf(
                    LessonEntry(1, "Математика", "204"),
                    LessonEntry(2, "Физкультура", "Спортзал"),
                    LessonEntry(3, "История", "305"),
                    LessonEntry(4, "Классный час", "204")
                )
            ),
            substitutions = emptyMap()
        )

        fun fromJson(json: JSONObject): ScheduleData {
            val className = json.optString("className", "6А").ifBlank { "6А" }
            val offset = json.optInt("bellOffsetMinutes", 2)
            val updated = json.optLong("updatedAtMillis", System.currentTimeMillis())

            val slots = parseBellSlots(json.optJSONArray("bellSlots"))
                .ifEmpty { defaultBellSlots() }
            val days = parseDays(json.optJSONObject("days"))
            val subs = parseSubstitutions(json.optJSONObject("substitutions"))

            return ScheduleData(
                className = className,
                bellOffsetMinutes = offset,
                bellSlots = slots,
                days = days,
                substitutions = subs,
                updatedAtMillis = updated
            )
        }

        fun fromPayloadAndMeta(
            className: String,
            bellOffsetMinutes: Int,
            payloadJson: String,
            updatedAtMillis: Long
        ): ScheduleData {
            val obj = JSONObject(payloadJson)
            val slots = parseBellSlots(obj.optJSONArray("bellSlots")).ifEmpty { defaultBellSlots() }
            val days = parseDays(obj.optJSONObject("days"))
            val subs = parseSubstitutions(obj.optJSONObject("substitutions"))
            return ScheduleData(
                className = className.ifBlank { "6А" },
                bellOffsetMinutes = bellOffsetMinutes,
                bellSlots = slots,
                days = days,
                substitutions = subs,
                updatedAtMillis = updatedAtMillis
            )
        }

        private fun parseBellSlots(arr: JSONArray?): List<BellSlot> {
            if (arr == null) return emptyList()
            val list = mutableListOf<BellSlot>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val num = o.optInt("lessonNumber", -1)
                val start = o.optString("start", "")
                val end = o.optString("end", "")
                if (num > 0 && start.isNotBlank() && end.isNotBlank()) {
                    list.add(BellSlot(num, start, end))
                }
            }
            return list.sortedBy { it.lessonNumber }
        }

        private fun parseDays(obj: JSONObject?): Map<Int, List<LessonEntry>> {
            if (obj == null) return emptyMap()
            val result = mutableMapOf<Int, List<LessonEntry>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val dayNum = k.toIntOrNull() ?: continue
                val arr = obj.optJSONArray(k) ?: continue
                val lessons = mutableListOf<LessonEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val num = o.optInt("lessonNumber", -1)
                    val subj = o.optString("subject", "").trim()
                    val room = o.optString("room", "").trim()
                    if (num > 0 && subj.isNotBlank()) {
                        lessons.add(LessonEntry(num, subj, room))
                    }
                }
                if (lessons.isNotEmpty()) {
                    result[dayNum] = lessons.sortedBy { it.lessonNumber }
                }
            }
            return result
        }

        private fun parseSubstitutions(obj: JSONObject?): Map<String, DaySubstitutions> {
            if (obj == null) return emptyMap()
            val result = mutableMapOf<String, DaySubstitutions>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val o = obj.optJSONObject(dateKey) ?: continue
                val note = o.optString("note", "")
                val arr = o.optJSONArray("overrides") ?: JSONArray()
                val items = mutableListOf<SubstitutionItem>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val num = item.optInt("lessonNumber", -1)
                    if (num > 0) {
                        items.add(
                            SubstitutionItem(
                                lessonNumber = num,
                                subject = item.optString("subject", "").trim(),
                                room = item.optString("room", "").trim(),
                                cancelled = item.optBoolean("cancelled", false)
                            )
                        )
                    }
                }
                result[dateKey] = DaySubstitutions(
                    targetDate = o.optString("targetDate", dateKey),
                    note = note,
                    overrides = items.sortedBy { it.lessonNumber }
                )
            }
            return result
        }
    }
}
