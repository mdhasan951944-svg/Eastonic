package com.eastonic.ai
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Msg(val fromUser: Boolean, val text: String)

class ConversationRepository(ctx: Context) {
    private val f = java.io.File(ctx.filesDir, "history.json")
    fun load(): List<Msg> = try {
        val a = JSONArray(f.readText()); (0 until a.length()).map { val o = a.getJSONObject(it); Msg(o.getBoolean("u"), o.getString("t")) }
    } catch (e: Exception) { emptyList() }
    fun save(list: List<Msg>) {
        val a = JSONArray(); list.takeLast(200).forEach { a.put(JSONObject().put("u", it.fromUser).put("t", it.text)) }
        f.writeText(a.toString())
    }
    fun clear() { f.delete() }
}
