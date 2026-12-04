package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.model.CustomTag
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CustomTagRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("whatsbot_custom_tags", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_TAGS = "tags_json"
    }

    init {
        if (!prefs.contains(KEY_TAGS)) {
            val defaultTags = listOf(
                CustomTag(
                    id = UUID.randomUUID().toString(),
                    tag = "#link_da_reuniao",
                    message = "Este é o link da reunião do Zoom*Congregação Central de Monte Santo de Minas* Quinta-feira 19h30: https://zoom.us/j/123456789"
                ),
                CustomTag(
                    id = UUID.randomUUID().toString(),
                    tag = "#id_pin",
                    message = "Ao conectar-se à sua congregação, utilize as seguintes informações: *Seleção América do Sul / Brasil* e insira seu PIN correspondente."
                ),
                CustomTag(
                    id = UUID.randomUUID().toString(),
                    tag = "#aplicativo_campo",
                    message = "Esse é o aplicativo usado na pregação. Funciona tanto em Android quanto em IOS. Baixe ele através do link oficial."
                )
            )
            saveAll(defaultTags)
        }
    }

    @Synchronized
    fun getAllTags(): List<CustomTag> {
        val jsonStr = prefs.getString(KEY_TAGS, "[]") ?: "[]"
        val list = mutableListOf<CustomTag>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val tag = obj.optString("tag", "")
                val message = obj.optString("message", "")
                if (tag.isNotBlank()) {
                    list.add(CustomTag(id = id, tag = tag, message = message))
                }
            }
        } catch (_: Exception) {}
        return list
    }

    @Synchronized
    fun saveTag(tag: CustomTag): CustomTag {
        val current = getAllTags().toMutableList()
        val formattedTagName = if (tag.tag.startsWith("#")) tag.tag.trim() else "#${tag.tag.trim()}"
        val normalizedTag = tag.copy(tag = formattedTagName)

        val existingIndex = current.indexOfFirst { it.id == normalizedTag.id || it.tag.equals(normalizedTag.tag, ignoreCase = true) }
        if (existingIndex >= 0) {
            current[existingIndex] = normalizedTag
        } else {
            current.add(normalizedTag)
        }
        saveAll(current)
        return normalizedTag
    }

    @Synchronized
    fun deleteTag(id: String): Boolean {
        val current = getAllTags().toMutableList()
        val removed = current.removeAll { it.id == id || it.tag.equals(id, ignoreCase = true) }
        if (removed) {
            saveAll(current)
        }
        return removed
    }

    private fun saveAll(list: List<CustomTag>) {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("tag", item.tag)
            obj.put("message", item.message)
            array.put(obj)
        }
        prefs.edit().putString(KEY_TAGS, array.toString()).apply()
    }
}
