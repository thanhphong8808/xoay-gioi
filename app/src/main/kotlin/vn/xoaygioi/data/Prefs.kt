package vn.xoaygioi.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import vn.xoaygioi.cube.Penalty
import vn.xoaygioi.cube.Solve

/** Lưu tiến độ học và lượt giải trên máy (SharedPreferences). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("xoaygioi", Context.MODE_PRIVATE)

    fun lessonDone(id: String) = sp.getBoolean("lesson_$id", false)
    fun setLessonDone(id: String) = sp.edit().putBoolean("lesson_$id", true).apply()
    fun practiceCount(id: String) = sp.getInt("practice_$id", 0)
    fun addPractice(id: String, clean: Boolean) {
        if (clean) sp.edit().putInt("practice_$id", practiceCount(id) + 1).apply()
    }

    var inspection: Boolean
        get() = sp.getBoolean("inspection", false)
        set(v) = sp.edit().putBoolean("inspection", v).apply()

    var turnSound: Boolean
        get() = sp.getBoolean("turn_sound", true)
        set(v) = sp.edit().putBoolean("turn_sound", v).apply()

    var turnHaptic: Boolean
        get() = sp.getBoolean("turn_haptic", true)
        set(v) = sp.edit().putBoolean("turn_haptic", v).apply()

    /** Kỷ lục giải trên khối ảo toàn màn hình (ms), -1 nếu chưa có. */
    fun virtualBest(n: Int) = sp.getLong("vbest_$n", -1L)
    fun setVirtualBest(n: Int, ms: Long) = sp.edit().putLong("vbest_$n", ms).apply()

    fun solves(n: Int): List<Solve> {
        val raw = sp.getString("solves_$n", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Solve(o.getLong("t"), Penalty.valueOf(o.optString("p", "OK")), o.optString("s"), o.optLong("at"))
            }
        } catch (e: Exception) { emptyList() }
    }

    fun saveSolves(n: Int, list: List<Solve>) {
        val arr = JSONArray()
        for (s in list.takeLast(1000)) arr.put(JSONObject().put("t", s.timeMs).put("p", s.penalty.name).put("s", s.scramble).put("at", s.at))
        sp.edit().putString("solves_$n", arr.toString()).apply()
    }
}
