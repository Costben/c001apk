package app.awavenue.c001apk.mcp

import app.awavenue.c001apk.model.ContentFilterEngine
import app.awavenue.c001apk.model.ContentFilterPreferences
import app.awavenue.c001apk.model.ContentRule
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.model.FilterKind
import app.awavenue.c001apk.model.FilterScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpCoolapkReaderTest {
    private class FakeFilter(
        private val blockedUsers: Set<String> = emptySet(),
        private val blockedTopics: Set<String> = emptySet(),
        preferences: ContentFilterPreferences = ContentFilterPreferences(),
    ) : McpVisibilityFilter {
        private val engine = ContentFilterEngine(preferences)

        override fun isVisible(entity: Entity, scope: FilterScope?): Boolean {
            if (entity.uid in blockedUsers) return false
            val tags = "${entity.tags},${entity.ttitle},${entity.relationRows.firstOrNull()?.title.orEmpty()}"
            if (blockedTopics.any { tags.contains(it) }) return false
            return engine.match(entity, scope) == null
        }

        override fun isUserBlocked(uid: String): Boolean = uid.isNotEmpty() && uid in blockedUsers

        override fun isTopicBlocked(title: String): Boolean = blockedTopics.any { title.contains(it) }
    }

    private fun entity(json: String) = Entity(Json.parseToJsonElement(json).jsonObject)

    @Test
    fun filtersBlockedUsersTopicsRulesAndNestedForwards() {
        val filter = FakeFilter(
            blockedUsers = setOf("42"),
            blockedTopics = setOf("禁言话题"),
            preferences = ContentFilterPreferences(
                enabled = true,
                rules = listOf(
                    ContentRule(
                        id = "r1",
                        title = "屏蔽推广",
                        kind = FilterKind.Text,
                        terms = listOf("广告推广"),
                    ),
                ),
            ),
        )

        val visibleFeed = entity(
            """{"id":"7","uid":"3","username":"正常用户","entityType":"feed","message":"正文内容","token":"secret"}""",
        )
        val blockedUserFeed = entity(
            """{"id":"8","uid":"42","username":"黑名单","entityType":"feed","message":"hidden"}""",
        )
        val ruleFilteredFeed = entity(
            """{"id":"9","uid":"5","username":"推广号","entityType":"feed","message":"这是广告推广"}""",
        )

        val searchResult = formatCoolapkMcpItems(
            "search",
            listOf(visibleFeed, blockedUserFeed, ruleFilteredFeed),
            filter,
        )
        assertFalse(searchResult.failed)
        assertTrue(searchResult.text.contains("正文内容"))
        assertFalse(searchResult.text.contains("hidden"))
        assertFalse(searchResult.text.contains("广告推广"))
        assertFalse(searchResult.text.contains("secret"))

        val feedWithBlockedForward = entity(
            """
            {
              "id":"7",
              "uid":"3",
              "username":"正常用户",
              "entityType":"feed",
              "message":"外层正文",
              "forwardSourceFeed":{"id":"99","uid":"42","username":"黑名单","entityType":"feed","message":"hidden"}
            }
            """,
        )
        val feedResult = formatCoolapkMcpItems("get_feed", listOf(feedWithBlockedForward), filter)
        assertTrue(feedResult.text.contains("https://www.coolapk.com/feed/7"))
        assertTrue(feedResult.text.contains("外层正文"))
        assertFalse(feedResult.text.contains("hidden"))

        val reply = entity("""{"id":"11","uid":"3","username":"评论者","entityType":"feed_reply","message":"一级评论"}""")
        val replyResult = formatCoolapkMcpItems("get_replies", listOf(reply), filter)
        assertTrue(replyResult.text.contains("一级评论"))

        val user = entity("""{"id":"3","uid":"3","username":"测试用户","bio":"个人简介"}""")
        val userResult = formatCoolapkMcpItems("get_user", listOf(user), filter)
        assertTrue(userResult.text.contains("个人简介"))

        val blockedTopic = entity("""{"id":"4","title":"禁言话题","description":"不应出现"}""")
        val topicResult = formatCoolapkMcpItems("get_topic", listOf(blockedTopic), filter)
        assertEquals("没有可显示的内容", topicResult.text)
    }
}
