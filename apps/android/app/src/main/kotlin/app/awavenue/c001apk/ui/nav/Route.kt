package app.awavenue.c001apk.ui.nav

import app.awavenue.c001apk.data.BlacklistType
import app.awavenue.c001apk.data.HistoryType
import app.awavenue.c001apk.model.Entity

/** The list kinds the `/ffflist` route serves, matching the Flutter enum of the same name. */
enum class FFFListType(val label: String) {
    Feed("我的动态"),
    Follow("我的关注"),
    Apk("应用关注"),
    UserFollow("TA关注的人"),
    Fan("TA的粉丝"),
    Recent("我的常去"),
    Like("我的赞"),
    Reply("我的回复"),
    ReplyMe("我收到的回复"),
    Fav("本地收藏"),
    History("浏览历史"),
    Collection("我的收藏"),
    CollectionItem("收藏夹"),
}

/** The notification lists behind `/notification`. 通知 is the combined comment stream. */
enum class NotificationType(val label: String, val endpoint: String) {
    /** Mentions in feeds; the list page merges [AtComment] into it so one tab answers “@我”. */
    At("@我", "/v6/notification/atMeList"),

    /** Mentions inside comments. Kept apart from [Comment]: the server files these separately. */
    AtComment("@我的评论", "/v6/notification/atCommentMeList"),

    /**
     * Comments on your feeds and replies to your comments. Coolapk has no list of its own for
     * these, so it reads the same stream as [System] and keeps only the comment rows.
     */
    Comment("评论", "/v6/notification/list"),

    Like("我收到的赞", "/v6/notification/feedLikeList"),
    Follow("好友关注", "/v6/notification/contactsFollowList"),
    Message("私信与信息", "/v6/message/list"),
    System("通知", "/v6/notification/list"),
}

/**
 * Every destination in the app, mirroring the Flutter router's route table. Arguments are typed
 * fields instead of the two ad-hoc maps GetX uses.
 */
sealed interface Route {
    data object Main : Route
    data object Login : Route
    data object AppUpdate : Route
    data object DownloadManager : Route
    data object Params : Route
    data object About : Route
    data object Settings : Route
    /** 设置分类页：外观、浏览、关注与屏蔽、交互反馈、应用更新、设备信息、反馈。 */
    data object SettingsAppearance : Route
    data object SettingsWideScreen : Route
    data object SettingsBrowse : Route
    data object SettingsBottomBar : Route
    data object SettingsContent : Route
    data object SettingsInteraction : Route
    data object SettingsUpdate : Route
    data object SettingsChangelog : Route
    data object SettingsDevice : Route
    data object McpSettings : Route
    data object SettingsBackup : Route
    data object SettingsFeedback : Route
    data object SettingsLabs : Route
    data object Accounts : Route
    data object LocalFollowList : Route
    data object Drafts : Route
    /** The long-post template importer: a document in, a draft or a composer out. */
    data object TemplateImport : Route
    /**
     * [preview] is the list entry the post was opened from, drawn while the full post loads.
     * [replyId] is the reply a link pointed at (`?rid=`); the page lists it first and scrolls to it.
     */
    data class Feed(val id: String, val preview: Entity? = null, val replyId: String = "") : Route
    /** [origin] is the reply being answered; the page lists it first and counts its answers from it. */
    data class Reply2Reply(
        val id: String,
        val replyId: String = "",
        val originUid: String = "",
        val origin: Entity? = null,
    ) : Route
    data class User(val uid: String) : Route
    data class Apk(val packageName: String) : Route
    data class ApkHistory(
        val packageName: String,
        val appName: String = "",
        val coolapkAppId: String = "",
        val coolapkVersionName: String = "",
        val coolapkVersionCode: Long = 0L,
        val coolapkSize: String = "",
        val logo: String = "",
        val wandoujiaAppId: Long = 0L,
    ) : Route
    data class Topic(val tag: String) : Route
    data class Product(val id: String) : Route
    /**
     * The ranking of other products a 机型话题 lists under its own: the row the API labels 参数 but
     * fills with 数码 entries. The bar offers it as 相关话题, since 参数 itself is the spec sheet.
     */
    data class RelatedTopics(val url: String) : Route
    data class Event(val id: String) : Route
    data class Search(val title: String, val pageType: String? = null, val pageParam: String? = null) : Route
    data class SearchResult(
        val keyword: String,
        val title: String,
        val pageType: String? = null,
        val pageParam: String? = null,
    ) : Route
    data class Web(val url: String, val isLogin: Boolean = false) : Route
    data class Carousel(val url: String, val title: String = "", val isInit: Boolean = true) : Route
    data class Dyh(val id: String, val title: String) : Route
    data class CoolPic(val title: String) : Route
    data class ImageView(val images: List<String>, val initialPage: Int = 0) : Route
    data class Notification(val type: NotificationType) : Route
    /** 通知: the shortcuts for 点赞/@我/私信 over the combined interaction stream. */
    data object NotificationCenter : Route
    data class FFFList(
        val type: FFFListType,
        val uid: String? = null,
        val id: String? = null,
        val title: String? = null,
    ) : Route
    data class History(val type: HistoryType) : Route
    data class Blacklist(val type: BlacklistType) : Route
    /** 内容过滤: the keyword, user and topic rules applied to every list. */
    data object ContentFilter : Route
    /** 秋风规则明细: the imported remote snapshot, one switch per rule. */
    data object TwilightRules : Route
    data class Chat(val ukey: String, val uid: String, val username: String) : Route
    data class Copy(val text: String) : Route
}
