package app.awavenue.c001apk.data

import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.Api
import app.awavenue.c001apk.network.ApiClient
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.network.Body
import app.awavenue.c001apk.network.FilePart
import app.awavenue.c001apk.network.HttpResponse
import app.awavenue.c001apk.network.readActionObject
import app.awavenue.c001apk.network.readApiObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A feed detail plus the two states only the detail endpoint can report. */
class FeedDetail(val feed: Entity, val isPublic: Boolean, val captchaVerification: String?)

/** The shape the write endpoints answer with: a message, a payload, or both. */
class ActionResult(val message: String, val data: JsonElement?) {
    // The feed like endpoints answer `{"count": n, ...}`; the reply ones a bare number.
    val count: String get() = when (data) {
        is JsonPrimitive -> data.content
        is JsonObject -> (data["count"] as? JsonPrimitive)?.content.orEmpty()
        else -> ""
    }

    /** The account-collection endpoints answer `{"collect": 1}` once the relation is written. */
    val collect: Int? get() = when (val payload = data) {
        is JsonPrimitive -> payload.content.toIntOrNull()
        is JsonObject -> (payload["collect"] as? JsonPrimitive)?.content?.toIntOrNull()
        else -> null
    }
}

/** What the login page needs before it can submit: the SESSID cookie and the form's hash. */
class LoginParams(val requestHash: String?)

class LoginOutcome(val success: Boolean, val message: String)

/**
 * Every Coolapk call the client makes. Endpoint paths, parameters and defaults are copied from
 * the Flutter client's `NetworkRepo` and the controllers that call the API directly.
 */
class CoolapkRepository(
    private val api: ApiClient,
    private val settings: AppSettings,
    private val session: SessionStore,
    private val accounts: AccountStore,
) {
    private class CachedDetail(val detail: FeedDetail, val at: Long)

    /**
     * Recently loaded feed bodies. Opening the same post again within a minute reuses the copy
     * instead of asking again: the detail endpoint answers bursts of requests with an access
     * challenge, and re-reading a post is common. Short-lived, so counts stay close to live.
     */
    private val detailCache = HashMap<String, CachedDetail>()
    private val detailCacheLock = Any()

    private fun cachedDetail(id: String, now: Long): FeedDetail? = synchronized(detailCacheLock) {
        val hit = detailCache[id]
        if (hit == null || now - hit.at > FeedDetailTtlMillis) {
            detailCache.remove(id)
            null
        } else {
            hit.detail
        }
    }

    private fun cacheDetail(id: String, detail: FeedDetail, now: Long) = synchronized(detailCacheLock) {
        if (detailCache.size >= 32) {
            detailCache.entries.removeAll { now - it.value.at > FeedDetailTtlMillis }
            if (detailCache.size >= 32) detailCache.clear()
        }
        detailCache[id] = CachedDetail(detail, now)
    }

    // ---- lists -------------------------------------------------------------------------------

    suspend fun homeFeed(page: Int, firstItem: String?, lastItem: String?): List<Entity> = parse(
        api.get(
            Api.HOME_FEED,
            mapOf(
                "page" to page,
                "firstLaunch" to 1,
                "installTime" to settings.installTime,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
                "ids" to "",
            ),
        ),
    )

    suspend fun dataList(
        url: String,
        title: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
        includeConfigCard: Boolean = false,
        skipCaptcha: Boolean = false,
        followRedirects: Boolean = true,
    ): List<Entity> = parse(
        api.get(
            Api.DATA_LIST,
            mapOf(
                "url" to url,
                "title" to title,
                "subTitle" to "",
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
                "page" to page,
            ),
            skipCaptcha = skipCaptcha,
            followRedirects = followRedirects,
        ),
        includeConfigCard = includeConfigCard,
    )

    /**
     * A list endpoint named by a path the caller owns, e.g. `/v6/page/dataList?url=...` or
     * `/v6/notification/list`. The path is appended to the API host verbatim, query string and all.
     */
    suspend fun listFromUrl(url: String, params: Map<String, Any?> = emptyMap()): List<Entity> =
        parse(api.get(Api.onApi(url), params))

    /** Any GET whose `data` is a single object. */
    suspend fun fromUrl(
        url: String,
        params: Map<String, Any?> = emptyMap(),
        skipCaptcha: Boolean = false,
        followRedirects: Boolean = true,
    ): Entity {
        val json = readApiObject(api.get(Api.onApi(url), params, skipCaptcha, followRedirects))
        return dataObject(json)
    }

    /** [includeTop] off leaves out pinned posts, which would break a newest-first merge. */
    suspend fun userFeed(
        uid: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
        includeTop: Boolean = true,
    ): List<Entity> = parse(
        api.get(
            Api.USER_FEED,
            mapOf(
                "uid" to uid,
                "page" to page,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
                "showAnonymous" to 0,
                "isIncludeTop" to if (includeTop) 1 else 0,
                "showDoing" to 0,
            ),
        ),
    )

    suspend fun feedReply(
        id: String,
        listType: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
        discussMode: Int = 1,
        feedType: String = "feed",
        blockStatus: Int = 0,
        fromFeedAuthor: Int = 0,
        skipCaptcha: Boolean = false,
        followRedirects: Boolean = true,
    ): List<Entity> = parse(
        api.get(
            Api.FEED_REPLY,
            mapOf(
                "id" to id,
                "listType" to listType,
                "page" to page,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
                "discussMode" to discussMode,
                "feedType" to feedType,
                "blockStatus" to blockStatus,
                "fromFeedAuthor" to fromFeedAuthor,
            ),
            skipCaptcha = skipCaptcha,
            followRedirects = followRedirects,
        ),
    )

    /** Sub-replies of one reply; same endpoint, different defaults. */
    suspend fun replyToReply(id: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> = parse(
        api.get(
            Api.FEED_REPLY_FROM_API,
            mapOf(
                "id" to id,
                "page" to page,
                "listType" to "",
                "discussMode" to 0,
                "feedType" to "feed_reply",
                "blockStatus" to 0,
                "fromFeedAuthor" to 0,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
            ),
        ),
    )

    suspend fun search(
        type: String,
        feedType: String?,
        sort: String?,
        searchValue: String,
        isStrict: Int?,
        pageType: String?,
        pageParam: String?,
        page: Int,
        firstItem: String?,
        lastItem: String?,
        skipCaptcha: Boolean = false,
        followRedirects: Boolean = true,
    ): List<Entity> = parse(
        api.get(
            Api.SEARCH,
            searchQueryParams(
                type = type,
                feedType = feedType,
                sort = sort,
                searchValue = searchValue,
                isStrict = isStrict,
                pageType = pageType,
                pageParam = pageParam,
                page = page,
                firstItem = firstItem,
                lastItem = lastItem,
            ),
            skipCaptcha = skipCaptcha,
            followRedirects = followRedirects,
        ),
    )

    suspend fun coolPic(tag: String, type: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> = parse(
        api.get(
            Api.PICTURE_LIST,
            mapOf(
                "tag" to tag,
                "type" to type,
                "page" to page,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
            ),
        ),
    )

    suspend fun dyhDetail(dyhId: String, type: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> = parse(
        api.get(
            Api.DYH_LIST,
            mapOf(
                "dyhId" to dyhId,
                "type" to type,
                "page" to page,
                "firstItem" to firstItem?.ifEmpty { null },
                "lastItem" to lastItem?.ifEmpty { null },
            ),
        ),
    )

    suspend fun messageList(page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl("/v6/message/list", pageParams(page, firstItem, lastItem))

    suspend fun notificationList(url: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl(url, pageParams(page, firstItem, lastItem))

    suspend fun chat(ukey: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl("/v6/message/chat", pageParams(page, firstItem, lastItem) + ("ukey" to ukey))

    suspend fun collectionList(page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl("/v6/collection/list", pageParams(page, firstItem, lastItem) + ("showDefault" to 0))

    suspend fun collectionItems(id: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl("/v6/collection/itemList", pageParams(page, firstItem, lastItem) + ("id" to id))

    suspend fun voteComments(fid: String, page: Int, firstItem: String?, lastItem: String?): List<Entity> = parse(
        api.get(
            Api.VOTE_COMMENT_LIST,
            pageParams(page, firstItem, lastItem) + ("fid" to fid),
        ),
    )

    suspend fun createUserVote(
        voteId: String,
        feedId: String,
        optionIds: List<String>,
        anonymous: Boolean,
    ): ActionResult {
        val fields = buildList {
            add("id" to voteId)
            optionIds.forEachIndexed { index, optionId ->
                add("select_option[$index]" to optionId)
            }
            add("anonymous_status" to if (anonymous) "1" else "0")
        }
        val response = api.post(Api.VOTE_CREATE_USER_VOTE, body = Body.Form(fields))
        val result = actionResult(readActionObject(response))
        if (feedId.isNotEmpty()) synchronized(detailCacheLock) { detailCache.remove(feedId) }
        return result
    }

    /**
     * The account's cloud browse history. Read-only: the client never uploads the local list, so
     * this answers what the signed-in account browsed on any device.
     */
    suspend fun cloudHistory(page: Int, firstItem: String?, lastItem: String?): List<CloudHistoryEntry> {
        if (!session.isLogin) throw ApiFailure(ApiFailureKind.Authentication, "登录后可查看云端浏览历史")
        val root = api.getJson(Api.HIT_HISTORY_LIST, pageParams(page, firstItem, lastItem))
        if (!session.isLogin) throw ApiFailure(ApiFailureKind.Authentication, "登录状态已失效，请重新登录")
        return CloudHistoryEntry.parse(root)
    }

    /**
     * The collections a feed may be saved to, each row flagged with this account's membership.
     * `uid` stays empty on purpose: the server then answers for the signed-in account.
     */
    suspend fun feedCollections(feedId: String, page: Int, lastItem: String?): List<Entity> =
        listFromUrl(
            "/v6/collection/list",
            pageParams(page, null, lastItem) +
                mapOf("uid" to "", "id" to feedId, "type" to "feed", "showDefault" to 1),
        )

    /** Adds [ids] and removes [cancelIds]; the answer carries `collect` for the resulting state. */
    suspend fun saveFeedCollections(feedId: String, ids: Set<String>, cancelIds: Set<String>): ActionResult =
        actionResult(
            readActionObject(
                api.post(
                    Api.COLLECTION_ADD_ITEM,
                    body = Body.Form(
                        listOf(
                            "id" to ids.joinToString(","),
                            "cancelId" to cancelIds.joinToString(","),
                            "targetId" to feedId,
                            "type" to "feed",
                        ),
                    ),
                ),
            ),
        )

    /** Creates a collection; the answer is the new row, id included. */
    suspend fun createCollection(title: String, isOpen: Boolean): Entity {
        val response = api.post(
            Api.COLLECTION_CREATE,
            body = Body.Multipart(
                listOf(
                    "title" to title,
                    "isOpen" to if (isOpen) "1" else "0",
                    "description" to "",
                    "pic" to "",
                    "sourceId" to "",
                ),
                emptyList(),
            ),
        )
        return dataObject(readApiObject(response))
    }

    suspend fun userList(url: String, uid: String?, id: String?, page: Int, firstItem: String?, lastItem: String?): List<Entity> =
        listFromUrl(
            url,
            pageParams(page, firstItem, lastItem) +
                mapOfNotNull(uid?.let { "uid" to it }, id?.let { "id" to it }),
        )

    suspend fun productCategoryList(): List<Entity> = parse(api.get(Api.PRODUCT_CATEGORY_LIST))

    // ---- details -----------------------------------------------------------------------------

    /**
     * The feed body. Access challenges fall back to the official public representation, which
     * cannot carry this account's like state — the caller is told through [FeedDetail.isPublic].
     */
    suspend fun feedDetail(id: String, verify: Boolean = false): FeedDetail {
        if (!Regex("^[0-9]+$").matches(id)) {
            throw ApiFailure(ApiFailureKind.InvalidResponse, "动态编号无效")
        }
        val startedAt = System.currentTimeMillis()
        // A checked copy is as good as a fresh one for a quick re-entry, and reusing it is what
        // keeps the challenge from coming back.
        if (!verify) cachedDetail(id, startedAt)?.let { return it }
        val response = api.get(Api.FEED_DETAIL, mapOf("id" to id), skipCaptcha = !verify)
        // The challenge arrives as HTTP 200 with a captcha envelope, so the envelope check is what
        // has to fall back — not the transport.
        val json = try {
            readApiObject(response)
        } catch (failure0: Throwable) {
            val failure = ApiFailure.from(failure0)
            if (verify) throw failure
            if (failure.kind !in setOf(ApiFailureKind.Captcha, ApiFailureKind.Authentication)) throw failure
            // The public page stands in for an anonymous reader, but it is not reachable on every
            // network; when it fails the caller still needs the challenge reason to offer the check.
            val public = runCatching { readApiObject(api.get(Api.publicFeed(id))) }.getOrElse { throw failure }
            return FeedDetail(dataObject(public), isPublic = true, captchaVerification = null)
                .also { cacheDetail(id, it, startedAt) }
        }
        return FeedDetail(dataObject(json), isPublic = false, captchaVerification = response.captchaVerification)
            .also { cacheDetail(id, it, startedAt) }
    }

    /** One reply by id. A nested reply's `rid` is the reply it answered, `0` for a top-level comment. */
    suspend fun replyDetail(id: String): Entity = fromUrl("/v6/feed/replyDetail", mapOf("id" to id))

    suspend fun userSpace(uid: String): Entity = fromUrl("/v6/user/space?uid=$uid")

    suspend fun appDetail(id: String): Entity = fromUrl("/v6/apk/detail", mapOf("id" to id, "installed" to 1))

    suspend fun topicDetail(tag: String): Entity = fromUrl("/v6/topic/newTagDetail", mapOf("tag" to tag))

    suspend fun productDetail(id: String): Entity = fromUrl("/v6/product/detail", mapOf("id" to id))

    /**
     * One variant's parameter table. The micro-page answers without the usual `data` envelope:
     * `title` and `dataRows` sit at the top level, so the body is decoded as-is.
     */
    suspend fun productConfigInfo(id: String): JsonObject {
        val response = api.get(Api.PRODUCT_CONFIG_INFO, mapOf("id" to id))
        if (response.code !in 200..299) throw ApiFailure.http(response.code)
        val root = runCatching { Json.parseToJsonElement(response.body) as? JsonObject }.getOrNull()
            ?: throw ApiFailure(ApiFailureKind.InvalidResponse, "参数响应格式异常，请稍后重试")
        if (root["dataRows"] == null && root["data"] == null) {
            val message = (root["message"] as? JsonPrimitive)?.content.orEmpty()
            throw ApiFailure(
                ApiFailureKind.Business,
                message.ifBlank { "参数数据为空，请稍后重试" },
            )
        }
        return root
    }

    suspend fun eventDetail(id: String): JsonObject = api.getJson(Api.EVENT_DETAIL, mapOf("id" to id))

    suspend fun profile(uid: String): Entity = fromUrl("/v6/user/profile", mapOf("uid" to uid), skipCaptcha = true)

    suspend fun checkLoginInfo(): Entity = fromUrl("/v6/account/checkLoginInfo", skipCaptcha = true)

    suspend fun checkCount(skipCaptcha: Boolean = false): Entity =
        fromUrl("/v6/notification/checkCount", skipCaptcha = skipCaptcha)

    // ---- writes ------------------------------------------------------------------------------

    suspend fun like(id: String, like: Boolean, isFeed: Boolean): ActionResult {
        val path = if (isFeed) {
            if (like) Api.FEED_UNLIKE else Api.FEED_LIKE
        } else {
            if (like) Api.FEED_UNLIKE_REPLY else Api.FEED_LIKE_REPLY
        }
        val response = api.post(
            path,
            query = mapOf("id" to id, "detail" to 0),
            body = Body.Form(listOf("trace" to "")),
        )
        val result = actionResult(readActionObject(response))
        // The cached body carries the old like count and state; a re-entry should see this one.
        if (isFeed) synchronized(detailCacheLock) { detailCache.remove(id) }
        return result
    }

    suspend fun deleteFeed(id: String): ActionResult = actionResult(readActionObject(api.post(Api.FEED_DELETE, mapOf("id" to id))))

    suspend fun deleteReply(id: String): ActionResult = actionResult(readActionObject(api.post(Api.FEED_DELETE_REPLY, mapOf("id" to id))))

    /**
     * Pins [replyId] on top of [feedId], or clears the feed's pinned reply. Only the feed author
     * may do this; the server enforces it. The cancel call keys off the feed alone because a feed
     * keeps at most one pinned reply.
     */
    suspend fun pinReply(feedId: String, replyId: String, pinned: Boolean): ActionResult {
        val fields = if (pinned) {
            listOf("replyId" to replyId, "feedId" to feedId)
        } else {
            listOf("feedId" to feedId)
        }
        val path = if (pinned) Api.FEED_ADD_REPLY_TOP else Api.FEED_CANCEL_REPLY_TOP
        return actionResult(readActionObject(api.post(path, body = Body.Form(fields))))
    }

    suspend fun deleteNotification(id: String): ActionResult =
        actionResult(readActionObject(api.post(Api.NOTIFICATION_DELETE, mapOf("id" to id))))

    suspend fun followUser(uid: String, follow: Boolean): ActionResult =
        actionResult(readActionObject(api.post(if (follow) Api.USER_UNFOLLOW else Api.USER_FOLLOW, mapOf("uid" to uid))))

    suspend fun followTag(tag: String, follow: Boolean): ActionResult =
        actionResult(readActionObject(api.post(if (follow) Api.FEED_UNFOLLOW_TAG else Api.FEED_FOLLOW_TAG, mapOf("tag" to tag))))

    suspend fun followApk(id: String, follow: Boolean): ActionResult =
        actionResult(readActionObject(api.post(if (follow) Api.APK_UNFOLLOW else Api.APK_FOLLOW, mapOf("id" to id))))

    /** The product follow state travels in a form body, not the query string. */
    suspend fun changeProductFollow(id: String, follow: Boolean): ActionResult {
        val response = api.post(
            Api.PRODUCT_CHANGE_FOLLOW,
            body = Body.Form(listOf("id" to id, "status" to if (follow) "0" else "1")),
        )
        return actionResult(readActionObject(response))
    }

    suspend fun postReply(id: String, type: String, fields: List<Pair<String, String>>, files: List<FilePart>): ActionResult {
        val response = api.post(
            Api.FEED_REPLY_POST,
            query = mapOf("id" to id, "type" to type),
            body = if (files.isEmpty()) Body.Form(fields) else Body.Multipart(fields, files),
        )
        return actionResult(readActionObject(response))
    }

    suspend fun createFeed(fields: List<Pair<String, String>>, files: List<FilePart>): ActionResult {
        val normalized = normalizeFeedFields(fields)
        val response = api.post(
            Api.FEED_CREATE,
            body = if (files.isEmpty()) Body.Form(normalized) else Body.Multipart(normalized, files),
        )
        return actionResult(readActionObject(response))
    }

    /** Fetches the editable raw fields and modification permission for an existing feed. */
    suspend fun feedChangeDetail(id: String): Entity =
        dataObject(api.getJson(Api.FEED_CHANGE_DETAIL, mapOf("id" to id)))

    /** Submits edits to an existing feed and drops its cached detail so re-entry sees the update. */
    suspend fun changeFeed(fields: List<Pair<String, String>>, files: List<FilePart> = emptyList()): ActionResult {
        val normalized = normalizeFeedFields(fields)
        val response = api.post(
            Api.FEED_CHANGE,
            body = if (files.isEmpty()) Body.Form(normalized) else Body.Multipart(normalized, files),
        )
        val result = actionResult(readActionObject(response))
        if (result.message.isEmpty()) {
            val id = normalized.firstOrNull { it.first == "id" }?.second
            if (!id.isNullOrEmpty()) synchronized(detailCacheLock) { detailCache.remove(id) }
        }
        return result
    }

    suspend fun sendMessage(uid: String, message: String, pic: String?): ActionResult {
        val fields = listOfNotNull("message" to message, pic?.let { "message_pic" to it })
        val response = api.post(Api.MESSAGE_SEND, query = mapOf("uid" to uid), body = Body.Form(fields))
        return actionResult(readActionObject(response))
    }

    suspend fun deleteMessage(ukey: String, id: String): ActionResult =
        actionResult(readActionObject(api.get(Api.MESSAGE_DELETE, mapOf("ukey" to ukey, "id" to id))))

    suspend fun appsUpdate(pkgs: String): JsonObject =
        api.postJson(Api.APK_CHECK_UPDATE, query = mapOf("coolmarket_beta" to 0), body = Body.Multipart(listOf("pkgs" to pkgs), emptyList()))

    // ---- redirect readers --------------------------------------------------------------------

    /** The APK download endpoint answers 302; the caller wants the target, not the body. */
    suspend fun appDownloadUrl(packageName: String, id: Int, versionCode: Int): String? = runCatching {
        api.get(
            Api.APK_DOWNLOAD,
            mapOf("pn" to packageName, "aid" to id, "vc" to versionCode, "extra" to ""),
            followRedirects = false,
        ).redirectTarget
    }.getOrNull()

    suspend fun messageImageUrl(id: String): String? = runCatching {
        api.get(Api.MESSAGE_SHOW_IMAGE, mapOf("id" to id, "type" to "s"), followRedirects = false).redirectTarget
    }.getOrNull()

    /** A live photo's MP4 is handed out as a short-lived redirect rather than stored in the JPEG. */
    suspend fun livePhotoVideoUrl(imageUrl: String): String? = runCatching {
        api.get(
            Api.LIVE_PHOTO_VIDEO,
            mapOf("picUrl" to imageUrl),
            skipCaptcha = true,
            followRedirects = false,
        ).redirectTarget?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }.getOrNull()

    // ---- captcha and upload ------------------------------------------------------------------

    suspend fun captchaImage(): ByteArray = api.getBytes(
        Api.ACCOUNT_CAPTCHA_IMAGE,
        mapOf("_" to System.currentTimeMillis(), "w" to 270, "h" to 113),
    )

    suspend fun requestValidate(code: String): String {
        val response = api.post(Api.ACCOUNT_REQUEST_VALIDATE, body = Body.Form(listOf("type" to "err_request_captcha", "code" to code)))
        val json = readApiObject(response)
        return (json["data"] as? JsonPrimitive)?.content.orEmpty()
    }

    suspend fun ossUploadPrepare(fields: List<Pair<String, String>>): JsonObject =
        api.postJson(Api.OSS_UPLOAD_PREPARE, body = Body.Form(fields))

    // ---- login -------------------------------------------------------------------------------

    /**
     * Walks the two-step login page handshake: the first response carries SESSID, the second
     * the HTML whose `data-request-hash` the password form must echo.
     */
    suspend fun loginParams(): LoginParams {
        val first = api.get(Api.LOGIN_PAGE)
        first.setCookies.firstOrNull()?.let { session.updateSessid(it.substringBefore(';')) }
        val page = api.get(Api.LOGIN_BY_COOLAPK)
        return LoginParams(requestHash = REQUEST_HASH.find(page.body)?.groupValues?.getOrNull(1))
    }

    suspend fun loginCaptchaImage(): ByteArray =
        api.getBytes("${Api.LOGIN_CAPTCHA_IMAGE}?${System.currentTimeMillis()}")

    suspend fun login(requestHash: String, account: String, password: String, captcha: String): LoginOutcome {
        val response = api.post(
            Api.LOGIN_BY_COOLAPK,
            body = Body.Form(
                listOf(
                    "submit" to "1",
                    "randomNumber" to TokenUtils.createRandomNumber(),
                    "requestHash" to requestHash,
                    "login" to account,
                    "password" to password,
                    "captcha" to captcha,
                    "code" to "",
                ),
            ),
        )
        val json = runCatching { Json.parseToJsonElement(response.body) as? JsonObject }.getOrNull()
            ?: throw ApiFailure(ApiFailureKind.InvalidResponse, "登录响应格式异常，请稍后重试")
        val status = (json["status"] as? JsonPrimitive)?.content.orEmpty()
        val message = (json["message"] as? JsonPrimitive)?.content.orEmpty()
        if (status != "1") return LoginOutcome(false, message)
        val uid = cookieParam(response.setCookies, "uid")
        val username = cookieParam(response.setCookies, "username")
        val token = cookieParam(response.setCookies, "token")
        if (uid.isNullOrEmpty() || username.isNullOrEmpty() || token.isNullOrEmpty()) {
            return LoginOutcome(false, message)
        }
        accounts.saveLogin(uid, username, token)
        return LoginOutcome(true, message)
    }

    /** The cookies are re-seeded by the web login flow, which reads them off the browser. */
    fun saveWebLogin(uid: String, username: String, token: String) = accounts.saveLogin(uid, username, token)

    // ---- parsing -----------------------------------------------------------------------------

    private fun parse(response: HttpResponse, includeConfigCard: Boolean = false): List<Entity> =
        parseList(readApiObject(response), includeConfigCard)

    private fun mapOfNotNull(vararg pairs: Pair<String, Any?>?): Map<String, Any?> =
        pairs.filterNotNull().toMap()

    private fun pageParams(page: Int, firstItem: String?, lastItem: String?): Map<String, Any?> = mapOf(
        "page" to page,
        "firstItem" to firstItem?.ifEmpty { null },
        "lastItem" to lastItem?.ifEmpty { null },
    )

    companion object {
        private val supportedTypes = setOf(
            "feed", "apk", "product", "user", "topic", "notification", "productBrand", "contacts",
            "recentHistory", "feed_reply", "message", "collection",
        )
        private val supportedTemplates = setOf(
            "imageCarouselCard_1", "iconLinkGridCard", "iconMiniScrollCard", "iconMiniGridCard",
            "imageSquareScrollCard", "titleCard", "iconScrollCard", "imageTextScrollCard",
            "iconTabLinkGridCard", "verticalColumnsFullPageCard", "noMoreDataCard", "time", "messageCard",
            "sortSelectCard", "subTabFeedCard6", "iconGridHorizonCard",
        )

        /** `data-request-hash` sits on the login page's `<Body>` element. */
        private val REQUEST_HASH = Regex("data-request-hash=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

        /** Reads `name=value` out of the last Set-Cookie carrying it, as the Flutter client does. */
        fun cookieParam(cookies: List<String>, name: String): String? = cookies
            .filter { it.contains("$name=") }
            .lastOrNull()
            ?.substringBefore(';')
            ?.removePrefix("$name=")
            ?.trim()

        fun dataObject(json: JsonObject): Entity {
            val data = json["data"]
            if (data == null || data is JsonNull) throw ApiFailure(ApiFailureKind.InvalidResponse, "服务器响应缺少数据字段，请稍后重试")
            return Entity(data as? JsonObject ?: JsonObject(emptyMap()))
        }

        fun actionResult(json: JsonObject): ActionResult {
            val message = (json["message"] as? JsonPrimitive)?.content.orEmpty()
            return ActionResult(message, json["data"])
        }

        /**
         * Flattens nested list cards, then keeps the entity kinds the client can render. The block
         * list and the content rules are applied by the list that shows the rows, not here, so a
         * hidden row can be counted and a page that is all hidden can be filled from the next one.
         */
        fun parseList(response: JsonObject, includeConfigCard: Boolean = false): List<Entity> {
            val data = response["data"] as? JsonArray ?: return emptyList()
            val templates = if (includeConfigCard) supportedTemplates + "configCard" else supportedTemplates
            return expandListCards(data)
                .mapNotNull { (it as? JsonObject)?.let(::Entity) }
                .filter { item ->
                    if (item.entityTemplate == "refreshCard" && "没有" in item.title) return@filter true
                    item.entityType in supportedTypes || item.entityTemplate in templates
                }
        }

        private fun expandListCards(items: List<JsonElement>, depth: Int = 0): List<JsonElement> {
            if (depth > 20) throw ApiFailure(ApiFailureKind.InvalidResponse, "服务器响应结构异常，请稍后重试")
            return items.flatMap { item ->
                val obj = item as? JsonObject
                val isListCard = (obj?.get("entityType") as? JsonPrimitive)?.content == "card" &&
                    (obj["entityTemplate"] as? JsonPrimitive)?.content == "listCard"
                if (isListCard) {
                    (obj["entities"] as? JsonArray)?.let { expandListCards(it, depth + 1) }.orEmpty()
                } else {
                    listOf(item)
                }
            }
        }
    }
}

/** How long a feed body stays reusable for a quick re-entry. */
private const val FeedDetailTtlMillis = 60_000L

/**
 * Fills the publish form's two visibility fields the way the official client expects them: the
 * review `status` stays "1", and 谁可以看 travels in `publish_status` ("1" only me, "0" public).
 * The composer sends the scope as `status` = "-1", which is what the older clients did.
 */
internal fun normalizeFeedFields(fields: List<Pair<String, String>>): List<Pair<String, String>> {
    val map = fields.toMap().toMutableMap()
    map.putIfAbsent("publish_status", if (map["status"] == "-1") "1" else "0")
    map["status"] = "1"
    return map.toList()
}

/**
 * Builds `/v6/search` query parameters.
 *
 * Coolapk only accepts `feedType`, `sort` and `isStrict` for `type=feed`; sending them on `apk`,
 * `game`, `product` or `user` searches causes the server to return an empty list.
 */
internal fun searchQueryParams(
    type: String,
    feedType: String?,
    sort: String?,
    searchValue: String,
    isStrict: Int?,
    pageType: String?,
    pageParam: String?,
    page: Int,
    firstItem: String?,
    lastItem: String?,
): Map<String, Any?> {
    val isFeed = type == "feed"
    return mapOf(
        "type" to type,
        "feedType" to if (isFeed) feedType else null,
        "sort" to if (isFeed) sort else null,
        "searchValue" to searchValue,
        "isStrict" to if (isFeed) isStrict else null,
        "pageType" to pageType?.ifEmpty { null },
        "pageParam" to pageParam?.ifEmpty { null },
        "page" to page,
        "firstItem" to firstItem?.ifEmpty { null },
        "lastItem" to lastItem?.ifEmpty { null },
        "showAnonymous" to -1,
    )
}
