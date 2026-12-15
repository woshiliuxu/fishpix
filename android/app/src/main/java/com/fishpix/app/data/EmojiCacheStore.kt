package com.fishpix.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 表情目录的本地快照：冷启动先用上次结果直接画，过期再后台静默刷新。
 *
 * 存两份：
 *  - 系统表情：`/me/settings/emotion-options` 的 groups（二维别名数组）+ defaults；
 *  - 我的图片表情：分组列表 + 已拉到的分组表情。
 *
 * 都是按登录用户的数据，退出登录 / 切号时必须一起清掉。
 */
class EmojiCacheStore(context: Context) {
    data class SystemSnapshot(
        val groups: List<List<String>>,
        val defaults: List<String>,
        val savedAt: Long,
    )

    data class MineSnapshot(
        val groups: List<EmojiGroup>,
        val itemsByGroup: Map<String, List<EmojiItem>>,
        val savedAt: Long,
    )

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSystem(): SystemSnapshot? = runCatching {
        val raw = prefs.getString(KEY_SYSTEM, null) ?: return@runCatching null
        val root = JSONObject(raw)
        val groups = root.optJSONArray("groups")?.let { outer ->
            buildList {
                for (i in 0 until outer.length()) {
                    val inner = outer.optJSONArray(i) ?: continue
                    val aliases = buildList {
                        for (j in 0 until inner.length()) {
                            inner.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    if (aliases.isNotEmpty()) add(aliases)
                }
            }
        }.orEmpty()
        val defaults = root.optJSONArray("defaults")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.orEmpty()
        SystemSnapshot(groups, defaults, root.optLong("savedAt", 0L))
    }.getOrNull()

    fun saveSystem(groups: List<List<String>>, defaults: List<String>, savedAt: Long) {
        runCatching {
            val root = JSONObject()
                .put("savedAt", savedAt)
                .put("groups", JSONArray(groups.map { JSONArray(it) }))
                .put("defaults", JSONArray(defaults))
            prefs.edit().putString(KEY_SYSTEM, root.toString()).apply()
        }
    }

    fun loadMine(): MineSnapshot? = runCatching {
        val raw = prefs.getString(KEY_MINE, null) ?: return@runCatching null
        val root = JSONObject(raw)
        val groups = root.optJSONArray("groups")?.let { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    add(
                        EmojiGroup(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            sort = item.optInt("sort"),
                            type = item.optInt("type"),
                        ),
                    )
                }
            }
        }.orEmpty()
        val itemsByGroup = buildMap {
            val obj = root.optJSONObject("items") ?: JSONObject()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val groupId = keys.next()
                val arr = obj.optJSONArray(groupId) ?: continue
                put(
                    groupId,
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            add(
                                EmojiItem(
                                    id = item.optString("id"),
                                    emojiId = item.optString("emojiId"),
                                    name = item.optString("name"),
                                    sort = item.optInt("sort"),
                                    url = item.optString("url"),
                                    groupId = item.optString("groupId"),
                                ),
                            )
                        }
                    },
                )
            }
        }
        MineSnapshot(groups, itemsByGroup, root.optLong("savedAt", 0L))
    }.getOrNull()

    fun saveMine(
        groups: List<EmojiGroup>,
        itemsByGroup: Map<String, List<EmojiItem>>,
        savedAt: Long,
    ) {
        runCatching {
            val arr = JSONArray()
            groups.forEach { g ->
                arr.put(
                    JSONObject()
                        .put("id", g.id)
                        .put("name", g.name)
                        .put("sort", g.sort)
                        .put("type", g.type),
                )
            }
            val itemsObj = JSONObject()
            itemsByGroup.forEach { (groupId, items) ->
                val list = JSONArray()
                items.forEach { item ->
                    list.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("emojiId", item.emojiId)
                            .put("name", item.name)
                            .put("sort", item.sort)
                            .put("url", item.url)
                            .put("groupId", item.groupId),
                    )
                }
                itemsObj.put(groupId, list)
            }
            val root = JSONObject()
                .put("savedAt", savedAt)
                .put("groups", arr)
                .put("items", itemsObj)
            prefs.edit().putString(KEY_MINE, root.toString()).apply()
        }
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "fishpix_emoji_cache"
        const val KEY_SYSTEM = "system"
        const val KEY_MINE = "mine"
    }
}
