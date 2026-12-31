package app.awavenue.c001apk.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import app.awavenue.c001apk.model.Entity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** One remembered feed: enough to render the row without a request. */
data class FavHistoryItem(
    val id: String,
    val uid: String,
    val username: String,
    val userAvatar: String,
    val message: String,
    val device: String,
    val dateline: Long,
    val time: Long,
) {
    fun toJson() = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("uid", JsonPrimitive(uid))
        put("username", JsonPrimitive(username))
        put("userAvatar", JsonPrimitive(userAvatar))
        put("message", JsonPrimitive(message))
        put("device", JsonPrimitive(device))
        put("dateline", JsonPrimitive(dateline))
        put("time", JsonPrimitive(time))
    }

    companion object {
        fun fromJson(obj: JsonObject) = FavHistoryItem(
            id = obj.text("id"),
            uid = obj.text("uid"),
            username = obj.text("username"),
            userAvatar = obj.text("userAvatar"),
            message = obj.text("message"),
            device = obj.text("device"),
            dateline = obj.text("dateline").toLongOrNull() ?: 0L,
            time = obj.text("time").toLongOrNull() ?: 0L,
        )

        private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
    }
}

enum class HistoryType(val label: String) { Fav("本地收藏"), History("浏览历史") }

/** The row's stored fields, as the entity a feed card and a feed page expect. */
internal fun FavHistoryItem.asEntity() = Entity(
    buildJsonObject {
        put("id", JsonPrimitive(id))
        put("uid", JsonPrimitive(uid))
        put("userInfo", buildJsonObject { put("username", JsonPrimitive(username)) })
        put("userAvatar", JsonPrimitive(userAvatar))
        put("message", JsonPrimitive(message))
        put("device_title", JsonPrimitive(device))
        put("dateline", JsonPrimitive(dateline))
    },
)

/**
 * Locally kept favourites and browse history, newest first. The Flutter client keeps these in
 * two Hive boxes; here they are two JSON maps in one preferences file.
 */
class HistoryStore(context: Context, private val appScope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)
    private val favorites = preference(KEY_FAV)
    private val visits = preference(KEY_HISTORY)

    val favFeeds get() = favorites.entries
    val historyFeeds get() = visits.entries

    fun isFav(id: String) = favFeeds.containsKey(id)

    fun toggleFav(item: FavHistoryItem) {
        favorites.entries = if (favFeeds.containsKey(item.id)) favFeeds - item.id else favFeeds + (item.id to item)
    }

    /** Records a browse, skipping one already present so the list does not reshuffle on reload. */
    fun record(item: FavHistoryItem) {
        if (historyFeeds.containsKey(item.id)) return
        visits.entries = historyFeeds + (item.id to item)
    }

    fun remove(type: HistoryType, id: String) {
        when (type) {
            HistoryType.Fav -> favorites.entries = favFeeds - id
            HistoryType.History -> visits.entries = historyFeeds - id
        }
    }

    fun clear(type: HistoryType) {
        when (type) {
            HistoryType.Fav -> favorites.entries = emptyMap()
            HistoryType.History -> visits.entries = emptyMap()
        }
    }

    fun list(type: HistoryType): List<FavHistoryItem> =
        (if (type == HistoryType.Fav) favFeeds else historyFeeds).values.sortedByDescending { it.time }

    fun exportMap(type: HistoryType): Map<String, FavHistoryItem> =
        if (type == HistoryType.Fav) favFeeds else historyFeeds

    fun replaceAll(favs: Map<String, FavHistoryItem>, history: Map<String, FavHistoryItem>) {
        favorites.entries = favs.toMap()
        visits.entries = history.toMap()
    }

    private fun preference(key: String) = HistoryPreference(
        scope = appScope,
        load = { read(key) },
        persist = { prefs.edit().putString(key, it).apply() },
    )

    private fun read(key: String): Map<String, FavHistoryItem> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            Json.parseToJsonElement(raw).jsonObject.mapValues { (_, value) -> FavHistoryItem.fromJson(value.jsonObject) }
        }.getOrDefault(emptyMap())
    }

    private companion object {
        const val KEY_FAV = "favFeed"
        const val KEY_HISTORY = "historyFeed"
    }
}

/**
 * One consumer per preference key. Each submission is a complete, immutable snapshot, so a burst
 * of edits needs only the latest pending snapshot. A slow encode cannot overwrite a newer clear
 * or restore, and leaving the detail screen does not cancel the write.
 */
internal class HistoryPreference(
    scope: CoroutineScope,
    load: () -> Map<String, FavHistoryItem>,
    persist: (String) -> Unit,
) {
    private val state by lazy { mutableStateOf(load()) }
    private val pending = Channel<Map<String, FavHistoryItem>>(Channel.CONFLATED)

    var entries: Map<String, FavHistoryItem>
        get() = state.value
        set(value) {
            state.value = value
            pending.trySend(value)
        }

    init {
        scope.launch(Dispatchers.IO) {
            // Load during startup. A very early read or edit shares this synchronized lazy
            // initialization, so it never sees a temporary empty map or loses the first edit.
            state
            for (values in pending) {
                val json = buildJsonObject { values.forEach { (id, item) -> put(id, item.toJson()) } }
                persist(json.toString())
            }
        }
    }
}
