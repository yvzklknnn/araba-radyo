package com.arabaradyosu.data

import org.json.JSONArray
import org.json.JSONObject

data class Station(
    val id: String,
    val name: String,
    val url: String,
    val favicon: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
) {
    /** Etiketlerden ilk birkaçı, listede alt satır olarak gösterilir. */
    val shortTags: String
        get() = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(3).joinToString(" · ")

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("url", url)
        .put("favicon", favicon)
        .put("tags", tags)
        .put("bitrate", bitrate)
        .put("codec", codec)

    companion object {
        fun fromJson(o: JSONObject): Station = Station(
            id = o.optString("id"),
            name = o.optString("name"),
            url = o.optString("url"),
            favicon = o.optString("favicon"),
            tags = o.optString("tags"),
            bitrate = o.optInt("bitrate"),
            codec = o.optString("codec"),
        )

        fun listToJson(list: List<Station>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(text: String?): List<Station> {
            if (text.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(text)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
