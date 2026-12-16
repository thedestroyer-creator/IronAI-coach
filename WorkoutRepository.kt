package com.ironai.coach.data

import android.content.Context
import com.ironai.coach.model.ExerciseSession
import com.ironai.coach.model.LoggedSet
import org.json.JSONArray
import org.json.JSONObject

data class AppState(
    val week: Int = 1,
    val activeDayId: String = "d1",
    val forceDeload: Boolean = false,
    val startDateIso: String = "2026-12-21",
    val logs: Map<String, List<ExerciseSession>> = emptyMap()
)

class WorkoutRepository(context: Context) {
    private val prefs = context.getSharedPreferences("ironai_prefs", Context.MODE_PRIVATE)

    fun load(): AppState {
        val raw = prefs.getString("state_json", null) ?: return AppState()
        return fromJsonString(raw) ?: AppState()
    }

    fun save(state: AppState) {
        prefs.edit().putString("state_json", toJsonString(state)).apply()
    }

    fun fromJsonString(raw: String): AppState? {
        return try {
            val obj = JSONObject(raw)
            if (!obj.has("logs")) return null
            val logsObj = obj.getJSONObject("logs")
            val logsMap = mutableMapOf<String, List<ExerciseSession>>()
            val keys = logsObj.keys()
            while (keys.hasNext()) {
                val exId = keys.next()
                val arr = logsObj.getJSONArray(exId)
                val sessions = mutableListOf<ExerciseSession>()
                for (i in 0 until arr.length()) {
                    val sObj = arr.getJSONObject(i)
                    val setsArr = sObj.getJSONArray("sets")
                    val sets = mutableListOf<LoggedSet>()
                    for (j in 0 until setsArr.length()) {
                        val setObj = setsArr.getJSONObject(j)
                        sets.add(
                            LoggedSet(
                                weightKg = setObj.getDouble("w"),
                                reps = setObj.getInt("r"),
                                rpe = setObj.optDouble("rpe", 8.0)
                            )
                        )
                    }
                    sessions.add(
                        ExerciseSession(
                            week = sObj.getInt("week"),
                            date = sObj.optString("date", ""),
                            sets = sets
                        )
                    )
                }
                logsMap[exId] = sessions
            }
            AppState(
                week = obj.optInt("week", 1).coerceIn(1, 52),
                activeDayId = obj.optString("activeDayId", "d1"),
                forceDeload = obj.optBoolean("forceDeload", false),
                startDateIso = obj.optString("startDateIso", "2026-12-21"),
                logs = logsMap
            )
        } catch (_: Exception) {
            null
        }
    }

    fun toJsonString(state: AppState): String {
        val obj = JSONObject()
        obj.put("week", state.week)
        obj.put("activeDayId", state.activeDayId)
        obj.put("forceDeload", state.forceDeload)
        obj.put("startDateIso", state.startDateIso)
        val logsObj = JSONObject()
        state.logs.forEach { (exId, sessions) ->
            val arr = JSONArray()
            sessions.forEach { sess ->
                val sObj = JSONObject()
                sObj.put("week", sess.week)
                sObj.put("date", sess.date)
                val setsArr = JSONArray()
                sess.sets.forEach { s ->
                    val setObj = JSONObject()
                    setObj.put("w", s.weightKg)
                    setObj.put("r", s.reps)
                    setObj.put("rpe", s.rpe)
                    setsArr.put(setObj)
                }
                sObj.put("sets", setsArr)
                arr.put(sObj)
            }
            logsObj.put(exId, arr)
        }
        obj.put("logs", logsObj)
        return obj.toString(2)
    }
}
