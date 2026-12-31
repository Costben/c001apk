package app.awavenue.c001apk.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.CounterButton
import app.awavenue.c001apk.ui.common.DeleteConfirmationDialog
import app.awavenue.c001apk.ui.common.MoreMenu
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.rememberDeleteConfirmation
import app.awavenue.c001apk.ui.common.rememberLinkOpener
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.text.HtmlText
import app.awavenue.c001apk.ui.text.HtmlTextDefaults
import app.awavenue.c001apk.ui.text.escapeHtml
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.squircle.squircleSurface
import io.github.suqi8.coui.kmp.theme.COUITheme

/** One row of a sheet menu, shared by the feed menu, the reply panel and the web page menu. */
@Composable
fun ActionSheetItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    color: Color = Color.Unspecified,
) {
    val tint = if (color == Color.Unspecified) COUITheme.colorScheme.onSurface else color
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = tint,
        )
        Spacer(Modifier.width(12.dp))
        Text(label, style = COUITheme.textStyles.subtitle, color = tint)
    }
}

/**
 * One reply. The geometry follows the Flutter `FeedReplyCard`: top-level replies sit on a
 * rounded container block, nested ones are flat rows inside their parent, and the reply-to-reply
 * page additionally marks the origin reply.
 */
@Composable
fun ReplyCard(
    reply: Entity,
    onOpenFeed: () -> Unit,
    modifier: Modifier = Modifier,
    containerHorizontalPadding: Dp = 10.dp,
    isReply2Reply: Boolean = false,
    isTopReply: Boolean = false,
    canPin: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    uid: String? = null,
    onBlock: ((uid: String, id: String?) -> Unit)? = null,
    onReply: ((id: String, username: String, fid: String?) -> Unit)? = null,
    onDelete: ((id: String, fid: String?) -> Unit)? = null,
    onLike: ((id: String, liked: Boolean) -> Unit)? = null,
    onShowReplies: ((reply: Entity) -> Unit)? = null,
) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val openLink = rememberLinkOpener()
    val isFeedReply = reply.string("fetchType") == "feed_reply"
    val isContainer = !isFeedReply || (isReply2Reply && !isTopReply)
    var panelOpen by remember { mutableStateOf(false) }
    // The menu sits under a reply that may be long; deleting it by accident is not recoverable.
    val deleteConfirm = rememberDeleteConfirmation()

    Box(
        modifier
            .fillMaxWidth()
            // Containers keep their own side margin in detail lists that no longer inset rows;
            // callers that already pad the card (such as EntityItem) pass 0.dp.
            .padding(horizontal = if (isContainer) containerHorizontalPadding else 0.dp)
            .then(
                if (isContainer) {
                    Modifier.squircleSurface(COUITheme.colorScheme.surfaceContainer, 12.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (isFeedReply && onReply != null) {
                            onReply(reply.id, reply.username, null)
                        } else {
                            onOpenFeed()
                        }
                    },
                    onLongClick = { navigator.push(Route.Copy(reply.message)) },
                )
                .padding(
                    start = if (isContainer) 10.dp else 16.dp,
                    end = if (isContainer) 10.dp else 16.dp,
                    top = if (isContainer) 10.dp else 12.dp,
                    bottom = if (isContainer) 10.dp else 12.dp,
                ),
            verticalAlignment = Alignment.Top,
        ) {
            NetworkImage(
                reply.userAvatar,
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .combinedClickable(onClick = { navigator.push(Route.User(reply.uid)) }),
                contentDescription = reply.username,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                HtmlText(
                    usernameHtml(reply, isReply2Reply, isTopReply, uid),
                    Modifier.padding(end = 15.dp),
                    style = HtmlTextDefaults.style(),
                    maxLines = 2,
                    badgeTags = true,
                )
                if (reply.message.isNotEmpty()) {
                    HtmlText(reply.message, style = HtmlTextDefaults.style())
                }
                if (reply.picArr.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    ImageGrid(reply.picArr, onClick = { index ->
                        navigator.push(Route.ImageView(reply.picArr, index))
                    })
                }
                val nestedFeed = reply.obj("feed")
                if (!isFeedReply && nestedFeed != null && !isReply2Reply) {
                    Spacer(Modifier.height(10.dp))
                    NestedFeed(nestedFeed, onClick = {
                        when {
                            nestedFeed.url.isNotEmpty() -> openLink(nestedFeed.url, "")
                            nestedFeed.id.isNotEmpty() -> navigator.push(Route.Feed(nestedFeed.id))
                        }
                    })
                }
                Spacer(Modifier.height(10.dp))
                ReplyBottomInfo(reply, onLike)
                val moreCount = reply.int("replyRowsMore") ?: 0
                if (!isReply2Reply && (reply.replyRows.isNotEmpty() || moreCount != 0)) {
                    Spacer(Modifier.height(10.dp))
                    NestedReplies(
                        reply = reply,
                        moreCount = moreCount,
                        onReply = onReply,
                        onBlock = onBlock,
                        onDelete = onDelete,
                        onShowReplies = onShowReplies,
                    )
                }
            }
        }
        val moreTopPadding = with(LocalDensity.current) {
            val topPadding = if (isContainer) 10.dp else 12.dp
            // Align the 36dp button center with the 15sp username's first-line visual center (~9.2sp).
            (topPadding + 9.2.sp.toDp() - 18.dp).coerceAtLeast(0.dp)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(top = moreTopPadding)) {
            IconButton(
                onClick = { panelOpen = true },
                minHeight = 36.dp,
            ) {
                Icon(
                    COUIIcons.More,
                    contentDescription = "更多",
                    tint = COUITheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
            }
            MoreMenu(
                show = panelOpen,
                onDismissRequest = { panelOpen = false },
                entries = replyMenuEntries(
                    reply = reply,
                    isOwn = reply.uid.isNotEmpty() && reply.uid == app.session.uid,
                    onCopy = { navigator.push(Route.Copy(reply.message)) },
                    onBlock = { onBlock?.invoke(reply.uid, null) },
                    onDelete = {
                        deleteConfirm.ask(if (isReply2Reply) "回复" else "评论") {
                            onDelete?.invoke(reply.id, null)
                        }
                    },
                    onReport = { navigator.push(Route.Web(Protocol.reportLink(reply.id, isReply = true))) },
                    onShowReplies = { onShowReplies?.invoke(reply) },
                    isPinned = isTopReply,
                    onTogglePin = onTogglePin?.takeIf { canPin },
                ),
            )
        }
    }

    DeleteConfirmationDialog(deleteConfirm)
}

private fun replyMenuEntries(
    reply: Entity,
    isOwn: Boolean,
    onCopy: () -> Unit,
    onBlock: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onShowReplies: () -> Unit,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
): List<Pair<String, () -> Unit>> = buildList {
    if (reply.message.isNotEmpty()) add("复制" to onCopy)
    if (onTogglePin != null) add((if (isPinned) "取消置顶" else "置顶") to onTogglePin)
    add("屏蔽" to onBlock)
    if (isOwn) add("删除" to onDelete)
    add("举报" to onReport)
    add("查看回复" to onShowReplies)
}

@Composable
private fun NestedReplies(
    reply: Entity,
    moreCount: Int,
    onReply: ((id: String, username: String, fid: String?) -> Unit)?,
    onBlock: ((uid: String, id: String?) -> Unit)?,
    onDelete: ((id: String, fid: String?) -> Unit)?,
    onShowReplies: ((reply: Entity) -> Unit)?,
) {
    val navigator = LocalNavigator.current
    val session = LocalApp.current.session
    // By id: the nested rows are read afresh on every pass, so the same reply is a new object each time.
    var panelFor by remember { mutableStateOf<String?>(null) }
    // One prompt for the whole strip: only one nested row's menu is open at a time anyway.
    val deleteConfirm = rememberDeleteConfirmation()
    Column(
        Modifier
            .fillMaxWidth()
            .squircleSurface(COUITheme.colorScheme.surfaceContainer, 12.dp),
    ) {
        reply.replyRows.forEach { nested ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .longPressBeforeLinks { panelFor = nested.id }
                    .combinedClickable(onClick = { onReply?.invoke(nested.id, nested.username, reply.id) })
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                HtmlText(
                    nestedReplyHtml(nested, reply),
                    style = HtmlTextDefaults.style().copy(fontSize = 14.sp),
                    badgeTags = true,
                    onTextClick = { onShowReplies?.invoke(reply) },
                    onShowTotalReply = { onShowReplies?.invoke(reply) },
                    picArr = nested.picArr,
                )
                MoreMenu(
                    show = panelFor == nested.id,
                    onDismissRequest = { panelFor = null },
                    entries = replyMenuEntries(
                        reply = nested,
                        isOwn = nested.uid.isNotEmpty() && nested.uid == session.uid,
                        onCopy = { navigator.push(Route.Copy(nested.message)) },
                        onBlock = { onBlock?.invoke(nested.uid, reply.id) },
                        onDelete = {
                            deleteConfirm.ask("回复") { onDelete?.invoke(nested.id, reply.id) }
                        },
                        onReport = { navigator.push(Route.Web(Protocol.reportLink(nested.id, isReply = true))) },
                        onShowReplies = { onShowReplies?.invoke(nested) },
                    ),
                )
            }
        }
        if (moreCount > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onShowReplies?.invoke(reply) })
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    "查看更多回复(${reply.replyNum})",
                    style = HtmlTextDefaults.style().copy(fontSize = 14.sp),
                    color = COUITheme.colorScheme.primary,
                )
            }
        }
    }

    DeleteConfirmationDialog(deleteConfirm)
}

/**
 * A long press on a row whose text carries links. The links take every touch that lands on them,
 * and a long press on one ends as its tap; watching the press before they see it lets the row's own
 * long press win anywhere on it.
 */
private fun Modifier.longPressBeforeLinks(onLongPress: () -> Unit): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    semantics { onLongClick { currentOnLongPress(); true } }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var ended = false
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    // Null once a scroll takes the touch over, which ends it just the same.
                    waitForUpOrCancellation(PointerEventPass.Initial)
                    ended = true
                }
                if (ended) return@awaitEachGesture
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnLongPress()
                // The rest of the touch belongs to the long press, so the release taps nothing.
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
}

@Composable
private fun NestedFeed(feed: Entity, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .squircleSurface(COUITheme.colorScheme.surface, 12.dp)
            .combinedClickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (feed.pic.isNotEmpty()) {
            NetworkImage(feed.pic, Modifier.size(40.dp), cornerRadius = 8.dp)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("@${feed.username}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stripTags(feed.message),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun ReplyBottomInfo(reply: Entity, onLike: ((id: String, liked: Boolean) -> Unit)?) {
    val app = LocalApp.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            fromToday(reply.dateline),
            modifier = Modifier.weight(1f),
            style = COUITheme.textStyles.footnote1,
            color = COUITheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (reply.replyNum.isNotEmpty()) {
            Icon(
                AppIcons.ChatBubbleOutlined,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                reply.replyNum,
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (reply.likeNum.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            val liked = reply.isLiked
            CounterButton(
                icon = if (liked) AppIcons.ThumbUp else AppIcons.ThumbUpOutlined,
                value = reply.likeNum,
                highlighted = liked,
                onClick = if (app.session.isLogin && onLike != null) {
                    { onLike(reply.id, liked) }
                } else {
                    null
                },
            )
        }
    }
}

/** The author line: the plain variant outside the reply-to-reply page, links inside it. */
private fun usernameHtml(reply: Entity, isReply2Reply: Boolean, isTopReply: Boolean, uid: String?): String {
    val username = escapeHtml(reply.username)
    if (!isReply2Reply) {
        val authorTag = if (reply.uid.isNotEmpty() && reply.uid == reply.string("feedUid")) " [楼主]" else ""
        val topTag = if (isTopReply) " [置顶]" else ""
        // The name is a link so it takes the primary colour, the same emphasis the reply-to-reply
        // page gives it, and a tap opens the author without stealing the row's reply action.
        val name = if (reply.uid.isNotEmpty()) "<a href=\"/u/${reply.uid}\">$username</a>" else username
        return "$name$authorTag$topTag"
    }
    val replyTag = when {
        reply.uid.isNotEmpty() && reply.uid == reply.string("feedUid") -> " [楼主] "
        reply.uid.isNotEmpty() && reply.uid == uid && !isTopReply -> " [层主] "
        else -> ""
    }
    val self = "<a href=\"/u/${reply.uid}\">$username$replyTag</a>"
    if (isTopReply) return self
    val ruid = reply.string("ruid")
    if (ruid.isEmpty() || ruid == "0") return self
    val rReplyTag = when {
        ruid == reply.string("feedUid") -> " [楼主] "
        ruid == uid -> " [层主] "
        else -> ""
    }
    return "${self}回复<a href=\"/u/$ruid\">${escapeHtml(reply.string("rusername"))}$rReplyTag</a>"
}

/** One nested reply, with the same tags and picture link the Flutter client builds. */
private fun nestedReplyHtml(nested: Entity, parent: Entity): String {
    val replyTag = when {
        nested.uid.isNotEmpty() && nested.uid == parent.string("feedUid") -> " [楼主] "
        nested.uid.isNotEmpty() && nested.uid == parent.uid -> " [层主] "
        else -> ""
    }
    val ruid = nested.string("ruid")
    val rReplyTag = when {
        ruid == parent.string("feedUid") -> " [楼主] "
        ruid == parent.uid -> " [层主] "
        else -> ""
    }
    // The Flutter client drops the name when the answer goes to the comment's author; it is kept here
    // so every row says whom it answers.
    val rusername = nested.string("rusername")
    val rReplyUser = if (ruid.isEmpty() || ruid == "0" || rusername.isEmpty()) {
        ""
    } else {
        "<a href=\"/u/$ruid\">${escapeHtml(rusername)}$rReplyTag</a>"
    }
    val replyPic = if (nested.picArr.isEmpty()) {
        ""
    } else {
        " <a href=\"${nested.pic}\">查看图片(${nested.picArr.size})</a>"
    }
    return "<a href=\"/u/${nested.uid}\">${escapeHtml(nested.username)}$replyTag</a>回复$rReplyUser: ${nested.message}$replyPic"
}

private val tagPattern = Regex("<[^>]*>")

private fun stripTags(html: String): String =
    tagPattern.replace(html, "").replace("&nbsp;", " ").replace("&amp;", "&").trim()
