package app.awavenue.c001apk.mcp

import app.awavenue.c001apk.data.BlacklistStore
import app.awavenue.c001apk.data.ContentGate
import app.awavenue.c001apk.data.CoolapkRepository
import app.awavenue.c001apk.data.SessionStore
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.model.FilterScope
import app.awavenue.c001apk.model.visibleFilterText
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.ui.feed.detail.ExportDocument
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

private val TAG_DISCUSSION_URL = Regex("^/(?:page\\?url=/)?(?:v6/)?topic/tagFeedList\\?")
private val SUPPORTED_TYPES = setOf("user", "feed", "topic", "feed_reply")
private const val MAX_ROWS = 20
private const val MAX_FIELD_CODE_POINTS = 800
private const val MAX_OUTPUT_CODE_POINTS = 40000

internal interface McpVisibilityFilter {
    fun isVisible(entity: Entity, scope: FilterScope?): Boolean
    fun isUserBlocked(uid: String): Boolean
    fun isTopicBlocked(title: String): Boolean
}

private class StoreMcpVisibilityFilter(
    private val gate: ContentGate,
    private val blacklist: BlacklistStore,
) : McpVisibilityFilter {
    override fun isVisible(entity: Entity, scope: FilterScope?): Boolean = gate.isVisible(entity, scope)
    override fun isUserBlocked(uid: String): Boolean = blacklist.isUserBlocked(uid)
    override fun isTopicBlocked(title: String): Boolean = blacklist.isTopicBlocked("", title, "")
}

/**
 * Read-only Coolapk adapter for [McpServer]. Uses silent background requests (no captcha prompt,
 * redirect following, or public-feed fallback) and enforces the user's blacklist & content filters.
 */
class CoolapkMcpReader(
    private val repository: CoolapkRepository,
    private val session: SessionStore,
    private val blacklist: BlacklistStore,
    private val contentGate: () -> ContentGate,
) : McpReader {
    override suspend fun read(name: String, args: JsonObject): McpToolResult {
        val generation = session.generation
        val page = (args["page"] as? JsonPrimitive)?.intOrNull ?: 1
        val id = (args["id"] as? JsonPrimitive)?.contentOrNull
        val filter = StoreMcpVisibilityFilter(contentGate(), blacklist)

        return try {
            val items: MutableList<Entity> = when (name) {
                "search" -> {
                    val searchType = when ((args["type"] as? JsonPrimitive)?.contentOrNull) {
                        "topic" -> "feedTopic"
                        "user" -> "user"
                        else -> "feed"
                    }
                    val query = (args["query"] as JsonPrimitive).content.trim()
                    repository.search(
                        type = searchType,
                        feedType = "all",
                        sort = "default",
                        searchValue = query,
                        isStrict = 0,
                        pageType = null,
                        pageParam = null,
                        page = page,
                        firstItem = null,
                        lastItem = null,
                        skipCaptcha = true,
                        followRedirects = false,
                    ).toMutableList()
                }

                "get_feed" -> mutableListOf(
                    repository.fromUrl(
                        "/v6/feed/detail",
                        mapOf("id" to id!!),
                        skipCaptcha = true,
                        followRedirects = false,
                    ),
                )

                "get_replies" -> repository.feedReply(
                    id = id!!,
                    listType = "lastupdate_desc",
                    page = page,
                    firstItem = null,
                    lastItem = null,
                    discussMode = 1,
                    feedType = "feed",
                    blockStatus = 0,
                    fromFeedAuthor = 0,
                    skipCaptcha = true,
                    followRedirects = false,
                ).toMutableList()

                "get_user" -> mutableListOf(
                    repository.fromUrl(
                        "/v6/user/space",
                        mapOf("uid" to (args["uid"] as JsonPrimitive).content),
                        skipCaptcha = true,
                        followRedirects = false,
                    ),
                )

                "get_topic" -> {
                    val rawTag = (args["tag"] as JsonPrimitive).content.trim()
                    val topic = repository.fromUrl(
                        "/v6/topic/newTagDetail",
                        mapOf("tag" to rawTag),
                        skipCaptcha = true,
                        followRedirects = false,
                    ).withEntityType("topic")
                    if (session.generation != generation) {
                        return McpToolResult("账号已切换，请重新查询", failed = true)
                    }
                    if (!isEntityVisible(topic, "topic", filter)) {
                        return McpToolResult("没有可显示的内容", failed = false)
                    }
                    val collected = mutableListOf(topic)
                    val tabs = topic.list("tabList")
                    val discussionTab = tabs.firstOrNull { TAG_DISCUSSION_URL.containsMatchIn(it.url) }
                    if (discussionTab != null || tabs.isNotEmpty()) {
                        val topicTag = topic.title.ifEmpty { rawTag }
                        val discussion = if (discussionTab == null) {
                            repository.search(
                                type = "feed",
                                feedType = "all",
                                sort = "default",
                                searchValue = topicTag,
                                isStrict = 0,
                                pageType = "tag",
                                pageParam = topicTag,
                                page = page,
                                firstItem = null,
                                lastItem = null,
                                skipCaptcha = true,
                                followRedirects = false,
                            )
                        } else {
                            repository.dataList(
                                url = discussionTab.url,
                                title = discussionTab.title.ifEmpty { "讨论" },
                                page = page,
                                firstItem = null,
                                lastItem = null,
                                skipCaptcha = true,
                                followRedirects = false,
                            )
                        }
                        if (session.generation != generation) {
                            return McpToolResult("账号已切换，请重新查询", failed = true)
                        }
                        collected += discussion.filter { it.entityType == "feed" }
                    }
                    collected
                }

                else -> throw IllegalArgumentException("Unsupported tool: $name")
            }

            if (session.generation != generation) {
                return McpToolResult("账号已切换，请重新查询", failed = true)
            }
            formatCoolapkMcpItems(name, items, filter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            McpToolResult(ApiFailure.from(e).message, failed = true)
        }
    }
}

internal fun formatCoolapkMcpItems(
    toolName: String,
    items: List<Entity>,
    filter: McpVisibilityFilter,
): McpToolResult {
    val rows = ArrayList<String>(items.size.coerceAtMost(MAX_ROWS))
    for (raw in items) {
        val type = when (toolName) {
            "get_feed" -> "feed"
            "get_user" -> "user"
            else -> raw.entityType
        }
        if (type !in SUPPORTED_TYPES) continue
        val sanitized = sanitizeEntity(raw.withEntityType(type), type, filter) ?: continue
        val uid = sanitized.uid.ifEmpty { if (type == "user") sanitized.id else "" }.ifEmpty { "未知" }
        val author = "${sanitized.username.ifEmpty { "匿名用户" }} (UID $uid)"
        val row = when (type) {
            "feed" -> if (toolName == "get_feed") {
                ExportDocument.from(sanitized).markdown().trim()
            } else {
                val replyCount = sanitized.replyNum.ifEmpty { sanitized.commentNum }.ifEmpty { "未知" }
                val title = plain(sanitized.messageTitle.ifEmpty { sanitized.title })
                val body = plain(sanitized.message)
                "### 动态 ${sanitized.id} · $author · 评论 $replyCount\n$title\n$body"
            }

            "feed_reply" -> "### 评论 ${sanitized.id} · $author\n${plain(sanitized.message)}"
            "user" -> "### $author\n${plain(sanitized.string("bio"))}"
            "topic" -> "### 话题 ${plain(sanitized.title)}\n${plain(sanitized.description.ifEmpty { sanitized.message })}"
            else -> continue
        }
        rows += row
        if (rows.size >= MAX_ROWS) break
    }
    val output = rows.joinToString("\n\n")
    if (output.isEmpty()) return McpToolResult("没有可显示的内容", failed = false)
    val truncated = if (output.codePointCount(0, output.length) > MAX_OUTPUT_CODE_POINTS) {
        "${takeCodePoints(output, MAX_OUTPUT_CODE_POINTS)}\n（内容已截断）"
    } else {
        output
    }
    return McpToolResult(truncated, failed = false)
}

private fun sanitizeEntity(
    entity: Entity,
    type: String,
    filter: McpVisibilityFilter,
    depth: Int = 0,
): Entity? {
    if (!isEntityVisible(entity, type, filter)) return null
    val forward = entity.forwardSourceFeed ?: return entity
    if (depth >= 3) return entity
    val sanitizedForward = sanitizeEntity(forward.withEntityType("feed"), "feed", filter, depth + 1)
    return if (sanitizedForward == null) {
        Entity(JsonObject(entity.json - "forwardSourceFeed"))
    } else {
        Entity(JsonObject(entity.json + ("forwardSourceFeed" to sanitizedForward.json)))
    }
}

private fun isEntityVisible(
    entity: Entity,
    type: String,
    filter: McpVisibilityFilter,
): Boolean {
    val scope = when (type) {
        "feed" -> FilterScope.Feed
        "feed_reply" -> FilterScope.Comment
        "user" -> FilterScope.User
        else -> null
    }
    if (scope != null && !filter.isVisible(entity, scope)) return false
    if (type == "topic" && filter.isTopicBlocked(entity.title)) return false
    if (type == "user" && filter.isUserBlocked(entity.uid.ifEmpty { entity.id })) return false
    return true
}

private fun Entity.withEntityType(type: String): Entity =
    if (entityType == type) this else Entity(JsonObject(json + ("entityType" to JsonPrimitive(type))))

private fun plain(source: String): String =
    takeCodePoints(visibleFilterText(source).trim(), MAX_FIELD_CODE_POINTS)

private fun takeCodePoints(text: String, maxCodePoints: Int): String {
    if (text.length <= maxCodePoints) return text
    var index = 0
    var count = 0
    while (index < text.length && count < maxCodePoints) {
        index = text.offsetByCodePoints(index, 1)
        count++
    }
    return text.substring(0, index)
}
