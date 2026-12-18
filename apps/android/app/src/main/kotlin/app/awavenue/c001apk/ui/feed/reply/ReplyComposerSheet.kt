package app.awavenue.c001apk.ui.feed.reply

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.awavenue.c001apk.data.Draft
import app.awavenue.c001apk.data.DraftImage
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.MoreMenu
import app.awavenue.c001apk.ui.common.NetworkImage
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.fromToday
import app.awavenue.c001apk.ui.common.rememberCapsuleShape
import app.awavenue.c001apk.ui.common.rememberSquircleShape
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.detail.LivePhotoVideo
import app.awavenue.c001apk.ui.feed.detail.OssUpload
import app.awavenue.c001apk.ui.feed.detail.OssUploadModel
import app.awavenue.c001apk.ui.feed.detail.SelectedImage
import app.awavenue.c001apk.ui.feed.detail.rememberImagePicker
import app.awavenue.c001apk.ui.text.EmojiEditText
import app.awavenue.c001apk.ui.text.EmojiSections
import app.awavenue.c001apk.ui.text.rememberEmojiInputState
import coil3.compose.AsyncImage
import io.github.suqi8.coui.kmp.anim.folmeSpring
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabGroup
import io.github.suqi8.coui.kmp.basic.GradientStrokeStyle
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.InnerShadowStyle
import io.github.suqi8.coui.kmp.basic.MaterialStrokeParams
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.materialShadowEdge
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Lock
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.icon.extended.Photos
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayLoadingDialog
import io.github.suqi8.coui.kmp.squircle.squircleSurface
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * What the composer is answering. [id] empty means a new feed rather than a reply; [title] carries
 * the user being answered, or the title of the target a new feed is published to.
 */
data class ReplyTarget(
    val id: String = "",
    val type: String = "feed",
    val targetType: String = "",
    val targetId: String = "",
    val title: String = "",
    val feedType: String = "feed",
    val fid: String = "",
    val isAnonymous: Boolean = false,
)

/**
 * Editable snapshot of an existing feed fetched from `GET /v6/feed/changeDetail`.
 * Preserves existing remote picture URLs and server-side metadata so editing text or visibility
 * does not drop attached links, titles or topic bindings.
 */
data class EditFeedInput(
    val id: String,
    val feedType: String = "feed",
    val message: String,
    val messageTitle: String = "",
    val picUrls: List<String> = emptyList(),
    val onlySelf: Boolean = false,
    val targetType: String = "",
    val targetId: String = "",
    val targetTitle: String = "",
    val extraFields: List<Pair<String, String>> = emptyList(),
) {
    companion object {
        private val preservedExtraKeys = listOf(
            "extra_title",
            "extra_url",
            "extra_pic",
            "extra_key",
            "extra_type",
            "disallow_reply",
            "is_anonymous",
            "location",
        )

        /**
         * Validates whether [detail] from `changeDetail` can be edited in this plain-text sheet.
         * Returns a user-facing reason when editing is disallowed, or `null` when editing may proceed.
         */
        fun unavailableReason(detail: Entity): String? = when {
            detail.id.isEmpty() -> "未获取到动态信息，请稍后重试"
            detail.string("is_html_article") == "1" -> "暂不支持编辑图文文章"
            detail.int("enableModify") == 0 -> "该动态暂不可编辑"
            else -> null
        }

        fun fromChangeDetail(detail: Entity): EditFeedInput {
            val picUrls = detail.picArr.ifEmpty {
                detail.pic.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            }
            val turl = detail.string("turl")
            val ttitle = detail.string("ttitle")
            val targetType = when {
                turl.startsWith("/t/") -> "tag"
                else -> detail.string("targetType")
            }
            val targetId = detail.string("targetId").ifEmpty { detail.string("tid").takeIf { it != "0" }.orEmpty() }
            val extra = preservedExtraKeys.mapNotNull { key ->
                val value = detail.string(key)
                if (value.isNotEmpty() && value != "0") key to value else null
            }
            return EditFeedInput(
                id = detail.id,
                feedType = detail.string("feedType").ifEmpty { "feed" },
                message = detail.message,
                messageTitle = detail.messageTitle,
                picUrls = picUrls,
                onlySelf = detail.isSelfOnly,
                targetType = targetType,
                targetId = targetId,
                targetTitle = ttitle,
                extraFields = extra,
            )
        }
    }
}

/** Merges retained remote URLs and newly uploaded local image URLs while preserving picker order. */
internal fun mergeUploadedPictures(
    images: List<SelectedImage>,
    uploadedLocalUrls: List<String>,
): List<String> {
    var localIndex = 0
    return buildList {
        for (image in images) {
            val remote = image.remoteUrl
            if (!remote.isNullOrEmpty()) {
                add(remote)
            } else if (localIndex < uploadedLocalUrls.size) {
                add(uploadedLocalUrls[localIndex++])
            }
        }
    }
}

/** Builds the form fields submitted to `POST /v6/feed/changeFeed`. */
internal fun buildEditFeedFields(
    editing: EditFeedInput,
    message: String,
    pic: String,
    onlySelf: Boolean,
    activeTarget: ReplyTarget,
): List<Pair<String, String>> {
    val fields = linkedMapOf<String, String>()
    for ((k, v) in editing.extraFields) fields[k] = v
    fields["id"] = editing.id
    fields["type"] = editing.feedType.ifEmpty { "feed" }
    if (editing.messageTitle.isNotEmpty()) fields["message_title"] = editing.messageTitle
    if (activeTarget.targetType.isNotEmpty()) fields["targetType"] = activeTarget.targetType
    if (activeTarget.targetId.isNotEmpty()) fields["targetId"] = activeTarget.targetId
    fields["message"] = message
    fields["status"] = if (onlySelf) "-1" else "1"
    fields["pic"] = pic
    return fields.entries.map { it.key to it.value }
}

/**
 * The reply and publish sheet, ported from the Flutter `ReplyPage`: pictures first go to OSS,
 * then the write endpoint is called, and the legacy picture captcha is answered inline when the
 * server asks for it.
 *
 * [draft] reopens a composition that was put aside: its text, pictures and target take the place
 * of the ones [target] would start with, and leaving the sheet again updates that same draft
 * instead of filing a second one. Closing a sheet with unsaved work asks whether to keep it.
 *
 * [editingFeed] opens the sheet in edit mode for an existing feed: retained remote URLs stay in
 * place without re-uploading, newly picked pictures upload to OSS, and saving calls `changeFeed`.
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun ReplyComposerSheet(
    target: ReplyTarget,
    onDismiss: () -> Unit,
    onPosted: () -> Unit,
    draft: Draft? = null,
    editingFeed: EditFeedInput? = null,
    onEdited: ((Entity?) -> Unit)? = null,
) {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val isEditing = editingFeed != null

    // A resumed draft carries its own target and content; an edit carries the feed's own target;
    // a fresh sheet starts from the target it was opened for.
    val initialTarget = remember(target, draft, editingFeed) {
        when {
            editingFeed != null -> ReplyTarget(
                id = "",
                type = "feed",
                targetType = editingFeed.targetType,
                targetId = editingFeed.targetId,
                title = editingFeed.targetTitle,
                feedType = editingFeed.feedType,
            )
            draft != null -> ReplyTarget(
                id = draft.replyId,
                type = draft.replyType,
                targetType = draft.targetType,
                targetId = draft.targetId,
                title = draft.title,
                feedType = draft.feedType,
            )
            else -> target
        }
    }
    var activeTarget by remember { mutableStateOf(initialTarget) }
    var appliedTopicTag by remember {
        mutableStateOf(
            if (initialTarget.targetType == "tag" && initialTarget.title.isNotEmpty()) {
                "#${initialTarget.title}#"
            } else {
                null
            },
        )
    }

    val initialText = editingFeed?.message
        ?: draft?.text
        ?: if (initialTarget.targetType == "tag" && initialTarget.title.isNotEmpty()) {
            "#${initialTarget.title}# "
        } else {
            ""
        }
    val initialOnlySelf = editingFeed?.onlySelf ?: (draft?.onlySelf == true)
    val input = rememberEmojiInputState(initialText)
    var onlySelf by remember { mutableStateOf(initialOnlySelf) }
    var expanded by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf<ComposerSubPanel?>(null) }
    var cachedTopics by remember { mutableStateOf<List<Entity>?>(null) }
    var cachedMentionUsers by remember { mutableStateOf<List<MentionCandidate>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    // 谁可以看 is asked in a dialog over the panel, the way the reference client does it.
    var visibilityMenu by remember { mutableStateOf(false) }
    var images by remember {
        mutableStateOf(
            editingFeed?.picUrls?.map { url ->
                SelectedImage(
                    path = url,
                    model = OssUploadModel(name = "", resolution = "", md5 = ""),
                    remoteUrl = url,
                )
            } ?: draft?.images.orEmpty().map { it.toSelectedImage() },
        )
    }
    // The id the draft box files this composition under: a resumed draft keeps its own, so
    // saving twice replaces rather than duplicates.
    val draftId = remember { draft?.id ?: UUID.randomUUID().toString() }
    val initialImages = remember {
        editingFeed?.picUrls?.map { it to false }
            ?: draft?.images.orEmpty().map { it.path to (it.liveVideoPath.isNotEmpty() && it.livePhotoEnabled) }
    }
    var askSave by remember { mutableStateOf(false) }
    var savingDraft by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var publishing by remember { mutableStateOf(false) }
    var captchaImage by remember { mutableStateOf<ByteArray?>(null) }
    var captchaCode by remember { mutableStateOf("") }
    // 导入草稿箱内容: the list, then — only when there is something to lose — the overwrite question.
    var pickingDraft by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Draft?>(null) }

    val hint = when {
        isEditing -> "编辑动态"
        activeTarget.id.isNotEmpty() -> "回复: ${activeTarget.title}"
        activeTarget.title.isNotEmpty() -> "发布于: ${activeTarget.title}"
        else -> "发布动态"
    }
    val canPublish = input.text.replace("\n", "").isNotEmpty() && !publishing

    // The sheet animates in before the field exists; the delay and the guard mirror the
    // Flutter client's deferred requestFocus.
    LaunchedEffect(Unit) {
        delay(300)
        input.focus()
    }

    val pickImages = rememberImagePicker(
        onLoading = { progress = it },
        onPicked = { picked ->
            val room = ComposerBudget.Images - images.size
            if (picked.size > room) context.toast("最多选择${ComposerBudget.Images}张图片")
            images = images + picked.take(room)
        },
    )

    // The draft question and the exit path sit above publish(), so a successful post can leave
    // through the same animation as a plain close.
    var shown by remember { mutableStateOf(true) }
    var closing by remember { mutableStateOf(false) }
    var afterExit by remember { mutableStateOf<(() -> Unit)?>(null) }

    /** Unsaved work: text that moved away from what the sheet opened with, or a changed picture set. */
    fun hasUnsavedWork(): Boolean =
        input.text.trim() != initialText.trim() ||
            images.map { it.path to (it.liveVideo != null && it.livePhotoEnabled) } != initialImages ||
            activeTarget != initialTarget ||
            onlySelf != initialOnlySelf

    /** Slides the panel out; [then] runs once it has left the screen. */
    fun leave(then: () -> Unit) {
        if (closing) return
        closing = true
        focusManager.clearFocus()
        afterExit = then
        shown = false
    }

    /** Leaving: work worth keeping is offered to the draft box first, an untouched sheet just folds. */
    fun requestClose() {
        if (closing || publishing) return
        if (askSave) {
            // The question is the library's dialog now, so its own answers settle it; this only
            // catches a backdrop tap that lands while it is up.
            askSave = false
            return
        }
        if (hasUnsavedWork()) {
            input.clearFocus()
            focusManager.clearFocus()
            askSave = true
        } else {
            leave(onDismiss)
        }
    }

    /** 继续编辑: the panel never moved, so all it takes is the keyboard back. */
    fun keepEditing() {
        askSave = false
        input.focus()
    }

    /** A second exit while the question is up: the composition is dropped, not filed. */
    fun discardDraft() {
        askSave = false
        leave(onDismiss)
    }

    /** 谁可以看 opens with the keyboard out of the way; picking a scope puts the caret back. */
    fun openVisibility() {
        input.clearFocus()
        focusManager.clearFocus()
        visibilityMenu = true
    }

    /** Keeps the scope, closes the dialog and returns to the field. */
    fun pickVisibility(selfOnly: Boolean) {
        onlySelf = selfOnly
        visibilityMenu = false
        input.focus()
    }

    fun togglePanel(panel: ComposerSubPanel) {
        if (activePanel == panel) {
            activePanel = null
            input.focus()
        } else {
            activePanel = panel
            input.clearFocus()
            focusManager.clearFocus()
        }
    }

    fun applyTopicSelection(title: String, id: String) {
        val cleanTitle = title.trim().removeSurrounding("#")
        if (cleanTitle.isEmpty()) return
        val newTag = "#$cleanTitle#"
        val oldTag = appliedTopicTag
        val current = input.text
        val updated = when {
            current.contains(newTag) -> current
            oldTag != null && current.startsWith("$oldTag ") -> "$newTag " + current.removePrefix("$oldTag ")
            oldTag != null && current.startsWith(oldTag) -> newTag + current.removePrefix(oldTag)
            oldTag != null && current.contains(oldTag) -> current.replaceFirst(oldTag, newTag)
            current.isEmpty() -> "$newTag "
            else -> "$newTag $current"
        }
        if (updated != current) input.replace(updated)
        appliedTopicTag = newTag
        activeTarget = activeTarget.copy(
            targetType = "tag",
            targetId = id,
            title = cleanTitle,
        )
        activePanel = null
        input.focus()
    }

    fun clearTopicSelection() {
        val oldTag = appliedTopicTag
        val current = input.text
        if (oldTag != null) {
            val updated = when {
                current.startsWith("$oldTag ") -> current.removePrefix("$oldTag ")
                current.startsWith(oldTag) -> current.removePrefix(oldTag)
                else -> current
            }
            if (updated != current) input.replace(updated)
        }
        appliedTopicTag = null
        activeTarget = ReplyTarget(feedType = activeTarget.feedType)
        activePanel = null
        input.focus()
    }

    fun insertMention(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) return
        input.insert("@$clean ")
        activePanel = null
        input.focus()
    }

    suspend fun publish() {
        if (publishing) return
        publishing = true
        var stage = if (isEditing) "准备保存" else "准备发布"
        try {
            var pic = ""
            val resolvedFeedType =
                if (activeTarget.targetType == "apk") "comment" else activeTarget.feedType.ifEmpty { "feed" }
            if (images.isNotEmpty()) {
                val localImages = images.filterNot { it.isRemote }
                val uploadedLocalUrls = if (localImages.isNotEmpty()) {
                    stage = "上传图片"
                    progress = "准备上传图片"
                    OssUpload.upload(
                        repository = app.repository,
                        images = localImages,
                        feedType = resolvedFeedType,
                        onProgress = { index, total -> progress = "正在上传图片 $index/$total" },
                    )
                } else {
                    emptyList()
                }
                pic = mergeUploadedPictures(images, uploadedLocalUrls).joinToString(",")
            }
            progress = if (isEditing) "正在保存" else "正在发布"
            val fields = mutableListOf("message" to input.text)
            if (editingFeed != null) {
                stage = "编辑动态"
                val editFields = buildEditFeedFields(
                    editing = editingFeed,
                    message = input.text,
                    pic = pic,
                    onlySelf = onlySelf,
                    activeTarget = activeTarget,
                )
                val result = app.repository.changeFeed(editFields)
                progress = null
                if (result.message.isNotEmpty()) {
                    context.toast(result.message)
                } else {
                    val updated = (result.data as? JsonObject)?.let(::Entity)
                    context.toast("修改成功")
                    leave {
                        onEdited?.invoke(updated)
                        onPosted()
                    }
                }
            } else if (activeTarget.id.isEmpty()) {
                stage = "发布动态"
                val feedFields = mutableListOf("type" to resolvedFeedType)
                if (activeTarget.fid.isNotEmpty()) feedFields += "fid" to activeTarget.fid
                if (activeTarget.targetType.isNotEmpty()) feedFields += "targetType" to activeTarget.targetType
                if (activeTarget.targetId.isNotEmpty()) feedFields += "targetId" to activeTarget.targetId
                feedFields += "message" to input.text
                feedFields += "status" to if (onlySelf) "-1" else "1"
                if (resolvedFeedType == "voteComment") {
                    feedFields += "is_anonymous" to if (activeTarget.isAnonymous) "1" else "0"
                }
                feedFields += "pic" to pic
                val result = app.repository.createFeed(feedFields, emptyList())
                progress = null
                if (result.message.isNotEmpty()) {
                    context.toast(result.message)
                } else {
                    context.toast("发布成功")
                    app.drafts.remove(draftId)
                    leave(onPosted)
                }
            } else {
                stage = "发表回复"
                fields += "replyAndForward" to if (onlySelf) "1" else "0"
                fields += "pic" to pic
                val result = app.repository.postReply(activeTarget.id, activeTarget.type, fields, emptyList())
                progress = null
                if (result.message.isNotEmpty()) {
                    context.toast(result.message)
                } else {
                    context.toast("回复成功")
                    app.drafts.remove(draftId)
                    leave(onPosted)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = ApiFailure.from(e)
            android.util.Log.w(
                "ReplyComposer",
                "publish failed stage=$stage kind=${failure.kind} http=${failure.httpStatus} msg=${failure.message}",
            )
            progress = null
            if (failure.kind == ApiFailureKind.Captcha) {
                loadCaptchaImage(app, context) { captchaImage = it }
            } else {
                context.toast(failure.message)
            }
        } finally {
            publishing = false
            progress = null
        }
    }

    /**
     * 导入草稿箱内容: the draft's words and pictures replace what is in the field, and the target is
     * left alone — the point of the entry is to carry a composition written somewhere else (a reply
     * to someone, a topic post) onto the page the sheet is open on now. Whatever the budget has to
     * cut is said out loud instead of dropped quietly.
     */
    fun importDraft(draft: Draft) {
        if (draft.text.isBlank() && draft.images.isEmpty()) {
            context.toast("这条草稿是空的")
            return
        }
        val text = draft.text.take(ComposerBudget.Message)
        val pictures = draft.images.take(ComposerBudget.Images)
        input.replace(text)
        images = pictures.map { it.toSelectedImage() }
        val cut = buildList {
            if (draft.text.length > text.length) {
                add("正文超过 ${ComposerBudget.Message} 字，已截到 ${text.length} 字")
            }
            if (draft.images.size > pictures.size) {
                add("图片超过 ${ComposerBudget.Images} 张，只带前 ${pictures.size} 张")
            }
        }
        context.toast(if (cut.isEmpty()) "已导入草稿" else "已导入草稿：${cut.joinToString("；")}")
        input.focus()
    }

    fun saveToDrafts() {
        if (savingDraft) return
        savingDraft = true
        scope.launch {
            val saved = runCatching {
                app.drafts.save(
                    id = draftId,
                    text = input.text,
                    images = images.map { it.toDraftImage() },
                    replyId = activeTarget.id,
                    replyType = activeTarget.type,
                    targetType = activeTarget.targetType,
                    targetId = activeTarget.targetId,
                    title = activeTarget.title,
                    feedType = activeTarget.feedType,
                    onlySelf = onlySelf,
                )
            }.getOrNull()
            savingDraft = false
            askSave = false
            if (saved == null) {
                context.toast("草稿保存失败")
            } else {
                context.toast("已保存到草稿箱")
                leave(onDismiss)
            }
        }
    }

    // The panel is the ColorOS 17 bottom-panel template: the sheet supplies the frosted surface and
    // its material rim, while the toolbar, the title, the status line and the capsule action are
    // laid out here at the template's measured rhythm. The drag bar stays hidden — the toolbar is
    // the panel's top row, and the sheet keeps its slim strip so the panel remains draggable.
    val imeInsets = WindowInsets.ime
    val expandProgressState = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = folmeSpring(damping = 1f, response = 0.35f),
        label = "composerExpand",
    )

    OverlayBottomSheet(
        show = shown,
        showDragHandle = false,
        insideMargin = DpSize(ComposerPanel.SideInset, 0.dp),
        panelPaddingBottom = 0.dp,
        allowDismiss = !expanded,
        enableNestedScroll = !expanded,
        onDismissRequest = { requestClose() },
        onDismissFinished = { afterExit?.invoke() },
    ) {
        // Back is answered inside the panel rather than left to the sheet's own handler: that one
        // slides the panel away before it asks, and an unsaved composition has to be offered to the
        // draft box while the work is still in place. With the question up, an exit drops it.
        // Disable as soon as the sheet starts folding away so another Back immediately hits beneath.
        BackHandler(enabled = shown && !closing) {
            when {
                askSave -> discardDraft()
                expanded -> expanded = false
                else -> requestClose()
            }
        }

        Column(Modifier.fillMaxWidth()) {
            // 关闭按钮、标题与更多菜单共用同一行工具栏，保持 ColorOS 17 顶栏 50dp 高度节奏。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ComposerPanel.ToolbarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CloseCapsule(onClick = { requestClose() })
                Text(
                    text = hint,
                    style = COUITheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    color = COUITheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                )
                if (isEditing) {
                    Spacer(Modifier.size(ComposerPanel.ToolbarButtonHeight))
                } else {
                    Box {
                        OverflowButton(onClick = { menuOpen = true })
                        MoreMenu(
                            show = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            entries = listOf(
                                // 导入草稿箱内容: any page can pull a composition written elsewhere onto
                                // itself. Only the words and the pictures travel — the target stays this
                                // sheet's, which is the whole reason the entry exists.
                                "导入草稿箱内容" to {
                                    if (app.drafts.drafts.isEmpty()) {
                                        context.toast("草稿箱是空的")
                                    } else {
                                        input.clearFocus()
                                        focusManager.clearFocus()
                                        pickingDraft = true
                                    }
                                },
                                // An untouched sheet has nothing worth filing; the box would just collect
                                // blanks, so the entry says so instead.
                                "保存到草稿箱" to {
                                    if (input.text.isNotBlank() || images.isNotEmpty()) {
                                        saveToDrafts()
                                    } else {
                                        context.toast("还没有写内容")
                                    }
                                },
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(ComposerPanel.ToolbarToBodyGap))
            // The sheet hands the content whatever is left once its toolbar and bottom gap are in,
            // so the field is capped by that leftover instead of by a guess about the window: with
            // the keyboard up the panel rides on it, and a field sized from the full window would
            // push the action off the bottom. Measured directly in a custom Layout rather than
            // BoxWithConstraints so per-frame IME height changes only re-measure instead of
            // recomposing the entire body.
            val compactHeightPx = remember { IntArray(1) }
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                content = {
                    // 0: Editor card — interpolates smoothly between its compact wrapped height and
                    // full available height using `expandProgressState`, while its inner editor
                    // stays bounded below the counter so text lines reveal/collapse without jumping
                    // or clipping.
                    Layout(
                        modifier = Modifier
                            .fillMaxWidth()
                            .squircleSurface(
                                color = COUITheme.colorScheme.surfaceContainer,
                                cornerRadius = ComposerPanel.EditorRadius,
                            )
                            .clipToBounds()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { input.focus() },
                        content = {
                            Box(Modifier.fillMaxWidth()) {
                                EmojiEditText(
                                    state = input,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 40.dp),
                                    hint = "说点什么…",
                                    maxCount = ComposerPanel.MaxMessage,
                                    minLines = 2,
                                    maxLines = if (expanded) Int.MAX_VALUE else 5,
                                    textStyle = COUITheme.textStyles.body1,
                                    onFocused = { activePanel = null },
                                )
                                ToolbarIcon(
                                    icon = if (expanded) AppIcons.CloseFullscreen else AppIcons.OpenInFull,
                                    selected = false,
                                    contentDescription = if (expanded) "收起全屏编辑" else "全屏编辑",
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp),
                                    buttonSize = 32.dp,
                                    iconSize = 18.dp,
                                ) {
                                    expanded = !expanded
                                }
                            }
                            Text(
                                text = "${input.text.length}/${ComposerPanel.MaxMessage}",
                                style = trimmedLineHeight,
                                fontSize = 12.sp,
                                lineHeight = 12.sp,
                                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                            )
                        },
                    ) { measurables, constraints ->
                        val maxW = constraints.maxWidth
                        val maxH = constraints.maxHeight
                        val expandProgress = expandProgressState.value
                        val counterPlaceable = measurables[1].measure(
                            constraints.copy(minWidth = 0, maxWidth = maxW, minHeight = 0, maxHeight = maxH),
                        )
                        val counterH = counterPlaceable.height
                        if (expanded) {
                            val startH = if (compactHeightPx[0] > 0) compactHeightPx[0].coerceAtMost(maxH) else maxH
                            val cardH = (startH + ((maxH - startH) * expandProgress)).roundToInt().coerceIn(0, maxH)
                            val editorAreaMaxH = (cardH - counterH).coerceAtLeast(0)
                            val editorPlaceable = measurables[0].measure(
                                constraints.copy(minWidth = maxW, maxWidth = maxW, minHeight = 0, maxHeight = editorAreaMaxH),
                            )
                            val finalH = cardH.coerceAtLeast(editorPlaceable.height + counterH).coerceAtMost(maxH)
                            layout(maxW, finalH) {
                                editorPlaceable.placeRelative(0, 0)
                                counterPlaceable.placeRelative(maxW - counterPlaceable.width, finalH - counterH)
                            }
                        } else {
                            val editorAreaMaxH = (maxH - counterH).coerceAtLeast(0)
                            val editorPlaceable = measurables[0].measure(
                                constraints.copy(minWidth = maxW, maxWidth = maxW, minHeight = 0, maxHeight = editorAreaMaxH),
                            )
                            val naturalH = (editorPlaceable.height + counterH).coerceAtMost(maxH)
                            compactHeightPx[0] = naturalH
                            val cardH = (naturalH + ((maxH - naturalH) * expandProgress)).roundToInt().coerceIn(naturalH, maxH)
                            layout(maxW, cardH) {
                                editorPlaceable.placeRelative(0, 0)
                                counterPlaceable.placeRelative(maxW - counterPlaceable.width, cardH - counterH)
                            }
                        }
                    }

                    // 1: Selected images strip
                    Box(Modifier.fillMaxWidth()) {
                        if (images.isNotEmpty()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                images.forEachIndexed { imageIndex, image ->
                                    Box(Modifier.size(64.dp)) {
                                        AsyncImage(
                                            model = image.remoteUrl ?: File(image.path),
                                            contentDescription = null,
                                            modifier = Modifier.size(64.dp).clip(rememberSquircleShape(10.dp)),
                                        )
                                        if (image.liveVideo != null) {
                                            Text(
                                                if (image.livePhotoEnabled) "实况" else "静态",
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp)
                                                    .clip(rememberSquircleShape(4.dp))
                                                    .background(
                                                        if (image.livePhotoEnabled) {
                                                            COUITheme.colorScheme.primaryContainer
                                                        } else {
                                                            Color.Black.copy(alpha = 0.55f)
                                                        },
                                                    )
                                                    .clickable {
                                                        images = images.mapIndexed { idx, item ->
                                                            if (idx == imageIndex) {
                                                                item.copy(livePhotoEnabled = !item.livePhotoEnabled)
                                                            } else {
                                                                item
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                                style = COUITheme.textStyles.footnote2,
                                                color = if (image.livePhotoEnabled) {
                                                    COUITheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    Color.White
                                                },
                                            )
                                        } else if (image.remoteUrl?.contains("-livepic@", ignoreCase = true) == true) {
                                            Text(
                                                "实况",
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp)
                                                    .clip(rememberSquircleShape(4.dp))
                                                    .background(COUITheme.colorScheme.primaryContainer)
                                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                                style = COUITheme.textStyles.footnote2,
                                                color = COUITheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        IconButton(
                                            onClick = { images = images.filterIndexed { idx, _ -> idx != imageIndex } },
                                            modifier = Modifier.align(Alignment.TopEnd).size(20.dp),
                                        ) {
                                            Icon(COUIIcons.Close, contentDescription = "移除", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2: Inline sub-panel (emoji / topic / mention)
                    Box(Modifier.fillMaxWidth()) {
                        when (activePanel) {
                            ComposerSubPanel.Emoji -> {
                                // 212dp lands exactly on a row boundary: a 32dp chip row, a 6dp gap, four 42dp grid
                                // rows and the closing 6dp, so switching tabs does not resize the sheet and the last
                                // row is never sliced.
                                EmojiPanel(
                                    modifier = Modifier.height(212.dp).padding(top = 8.dp),
                                    onPick = { emoji -> input.insert(emoji) },
                                )
                            }
                            ComposerSubPanel.Topic -> {
                                TopicInlinePanel(
                                    modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                    currentTopicTitle = if (activeTarget.targetType == "tag") activeTarget.title else "",
                                    cachedRecommended = cachedTopics,
                                    onLoadedRecommended = { cachedTopics = it },
                                    onPick = { title, id -> applyTopicSelection(title, id) },
                                    onClear = { clearTopicSelection() },
                                )
                            }
                            ComposerSubPanel.Mention -> {
                                MentionInlinePanel(
                                    modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                    cachedRecommended = cachedMentionUsers,
                                    onLoadedRecommended = { cachedMentionUsers = it },
                                    onPick = { username -> insertMention(username) },
                                )
                            }
                            null -> Unit
                        }
                    }

                    // 3: Footer (tools row + primary action capsule)
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(ComposerPanel.ToolsGap))
                        // One row for the field's tools: topic, pictures, emoji and @ on the start side,
                        // the visibility toggle on the end side, where the template puts its non-primary controls.
                        Row(
                            Modifier.fillMaxWidth().height(ComposerPanel.ToolsHeight),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (activeTarget.id.isEmpty() && activeTarget.targetType != "apk") {
                                ToolbarIcon(
                                    icon = AppIcons.Tag,
                                    selected = activePanel == ComposerSubPanel.Topic || activeTarget.targetType == "tag",
                                    contentDescription = "选择话题",
                                ) {
                                    togglePanel(ComposerSubPanel.Topic)
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            ToolbarIcon(
                                icon = COUIIcons.Photos,
                                selected = false,
                                contentDescription = "添加图片",
                            ) { pickImages() }
                            Spacer(Modifier.width(8.dp))
                            ToolbarIcon(
                                icon = AppIcons.EmojiEmotions,
                                selected = activePanel == ComposerSubPanel.Emoji,
                                contentDescription = "表情",
                            ) {
                                togglePanel(ComposerSubPanel.Emoji)
                            }
                            if (activeTarget.id.isEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                ToolbarIcon(
                                    icon = AppIcons.AlternateEmail,
                                    selected = activePanel == ComposerSubPanel.Mention,
                                    contentDescription = "提及用户",
                                ) {
                                    togglePanel(ComposerSubPanel.Mention)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (activeTarget.id.isEmpty()) {
                                // 谁可以看: the official publish form's visibility, shown as the current scope so the
                                // choice is visible without opening the sheet.
                                Row(
                                    Modifier
                                        .clip(rememberCapsuleShape())
                                        .clickable { openVisibility() }
                                        .padding(start = 8.dp, end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (onlySelf) COUIIcons.Lock else COUIIcons.Community,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (onlySelf) {
                                            COUITheme.colorScheme.onSurface
                                        } else {
                                            COUITheme.colorScheme.onSurfaceVariantSummary
                                        },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (onlySelf) "仅自己可见" else "所有人可见",
                                        style = COUITheme.textStyles.body2,
                                        color = if (onlySelf) {
                                            COUITheme.colorScheme.onSurface
                                        } else {
                                            COUITheme.colorScheme.onSurfaceVariantSummary
                                        },
                                        maxLines = 1,
                                    )
                                }
                            } else {
                                Row(
                                    Modifier
                                        .clip(rememberCapsuleShape())
                                        .clickable { onlySelf = !onlySelf }
                                        .padding(start = 4.dp, end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        state = if (onlySelf) ToggleableState.On else ToggleableState.Off,
                                        onClick = null,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        "回复并转发",
                                        style = COUITheme.textStyles.body2,
                                        color = if (onlySelf) {
                                            COUITheme.colorScheme.onSurface
                                        } else {
                                            COUITheme.colorScheme.onSurfaceVariantSummary
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(ComposerPanel.ActionGap))
                        ActionCapsule(
                            text = if (isEditing) "保存" else "发布",
                            enabled = canPublish,
                            onClick = { scope.launch { publish() } },
                        )
                    }
                },
            ) { measurables, constraints ->
                val maxW = constraints.maxWidth
                val maxH = constraints.maxHeight
                val loose = constraints.copy(
                    minWidth = maxW,
                    maxWidth = maxW,
                    minHeight = 0,
                    maxHeight = maxH,
                )
                val imagesPlaceable = measurables[1].measure(loose)
                val footerPlaceable = measurables[3].measure(loose)
                val baseBelowPx = imagesPlaceable.height + footerPlaceable.height
                val minEditorPx = ComposerPanel.MinEditorHeight.roundToPx()
                val subPanelPlaceable = when (activePanel) {
                    null -> measurables[2].measure(loose.copy(minHeight = 0, maxHeight = 0))
                    ComposerSubPanel.Emoji -> measurables[2].measure(loose)
                    ComposerSubPanel.Topic, ComposerSubPanel.Mention -> {
                        val minPickerPx = 156.dp.roundToPx()
                        val maxPickerPx = ComposerPanel.PickerHeight.roundToPx()
                        val pickerH = maxPickerPx
                            .coerceAtMost((maxH - baseBelowPx - minEditorPx).coerceAtLeast(minPickerPx))
                            .coerceIn(0, maxH)
                        measurables[2].measure(loose.copy(minHeight = pickerH, maxHeight = pickerH))
                    }
                }
                val belowPx = baseBelowPx + subPanelPlaceable.height
                val editorMaxPx = (maxH - belowPx).coerceAtLeast(minEditorPx).coerceIn(0, maxH)
                val editorPlaceable = measurables[0].measure(loose.copy(minHeight = 0, maxHeight = editorMaxPx))
                val totalH = (
                    editorPlaceable.height +
                        imagesPlaceable.height +
                        subPanelPlaceable.height +
                        footerPlaceable.height
                    ).coerceIn(constraints.minHeight, maxH)
                layout(maxW, totalH) {
                    var y = 0
                    editorPlaceable.placeRelative(0, y)
                    y += editorPlaceable.height
                    imagesPlaceable.placeRelative(0, y)
                    y += imagesPlaceable.height
                    subPanelPlaceable.placeRelative(0, y)
                    y += subPanelPlaceable.height
                    footerPlaceable.placeRelative(0, y)
                }
            }
            // The panel runs to the window edge and pads itself clear of the gesture bar; sitting
            // on the IME, the same gap would read as dead space, so it shrinks to the native
            // keyboard spacing. The two gaps are blended over the last stretch of the keyboard's
            // travel instead of switched the moment the IME reaches zero — a switch lands on a
            // frame of its own and reads as a flash. Reading `imeInsets.getBottom(this)` in the
            // layout phase keeps the transition continuous on every frame without recomposing the
            // composer sheet. The library's own 60dp foot padding stays off for the same reason.
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val kbPx = imeInsets.getBottom(this)
                        val rangePx = ComposerPanel.KeyboardGapRange.toPx()
                        val progress = if (rangePx > 0f) (kbPx / rangePx).coerceIn(0f, 1f) else 1f
                        val bottomPx = ComposerPanel.BottomInset.toPx()
                        val keyboardBottomPx = ComposerPanel.KeyboardBottomInset.toPx()
                        val gapPx = (bottomPx + (keyboardBottomPx - bottomPx) * progress)
                            .roundToInt()
                            .coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = gapPx, maxHeight = gapPx),
                        )
                        layout(placeable.width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    },
            )
        }
    }

    // The question the close path raises, as the library's centered alert dialog: 继续编辑 is the
    // negative answer, 保存 the positive one, and an exit while it is up drops the composition
    // instead of filing it. In edit mode, closing offers to discard changes instead of filing a draft.
    OverlayAlertDialog(
        buttonColors = appDialogButtonColors(),
        show = askSave,
        title = if (isEditing) "放弃修改？" else "保存到草稿箱？",
        summary = if (isEditing) "已修改的内容尚未保存，退出后将丢失这些改动。" else "这次编辑还没发布，存进草稿箱下次可以接着写。",
        cancelText = "继续编辑",
        confirmText = if (isEditing) "放弃" else "保存",
        onCancel = { keepEditing() },
        onConfirm = { if (isEditing) discardDraft() else saveToDrafts() },
    ) {
        BackHandler(enabled = askSave) { discardDraft() }
    }

    // 谁可以看: the publish form's visibility, asked as a dialog over the panel. Only a fresh feed
    // has it; a reply carries 回复并转发 in the same corner instead.
    if (visibilityMenu) {
        VisibilityDialog(
            onlySelf = onlySelf,
            onPick = { pickVisibility(it) },
            onDismiss = {
                visibilityMenu = false
                input.focus()
            },
        )
    }

    // 导入草稿箱内容: the list, then the overwrite question only when the field already holds work.
    if (pickingDraft) {
        DraftPickerDialog(
            drafts = app.drafts.drafts,
            onPick = { picked ->
                pickingDraft = false
                if (input.text.isNotBlank() || images.isNotEmpty()) {
                    pendingImport = picked
                } else {
                    importDraft(picked)
                }
            },
            onDismiss = {
                pickingDraft = false
                input.focus()
            },
        )
    }

    pendingImport?.let { picked ->
        OverlayAlertDialog(
            buttonColors = appDialogButtonColors(),
            show = true,
            title = "覆盖当前内容？",
            summary = "发布框里的文字和图片会被这条草稿替换。",
            cancelText = "取消",
            confirmText = "覆盖",
            onCancel = {
                pendingImport = null
                input.focus()
            },
            onConfirm = {
                pendingImport = null
                importDraft(picked)
            },
        )
    }

    OverlayLoadingDialog(show = progress != null, text = progress)


    captchaImage?.let { bytes ->
        CaptchaDialog(
            bytes = bytes,
            code = captchaCode,
            onCodeChange = { captchaCode = it.filter { ch -> ch.isLetterOrDigit() }.take(4) },
            onCancel = { captchaImage = null },
            onConfirm = {
                val code = captchaCode
                captchaImage = null
                scope.launch {
                    try {
                        val result = app.repository.requestValidate(code)
                        if (result == "验证通过") {
                            publish()
                        } else {
                            context.toast(result)
                            loadCaptchaImage(app, context) { captchaImage = it }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        context.toast(ApiFailure.from(e).message)
                        loadCaptchaImage(app, context) { captchaImage = it }
                    }
                }
            },
        )
    }
}

private suspend fun loadCaptchaImage(
    app: app.awavenue.c001apk.C001apkApp,
    context: android.content.Context,
    onLoaded: (ByteArray) -> Unit,
) {
    try {
        val bytes = app.repository.captchaImage()
        if (bytes.isNotEmpty()) onLoaded(bytes)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        context.toast("无法获取验证码：${ApiFailure.from(e).message}")
    }
}

/**
 * Geometry of the ColorOS 17 panel template, taken from the library's demo at the 3.875 px/dp it was
 * measured on: a 10dp handle strip, a 50dp toolbar carrying a 60x40 close capsule and a 40dp
 * overflow circle, a 28sp title, a 12sp status line, the body, one tool row and a 44dp capsule
 * action, closing on a 40dp bottom inset.
 */
/**
 * How much of a draft the sheet will take.
 *
 * This client has one composer for everything: a feed and a reply both send `message` and `pic` to
 * the same form, the field filters at [ComposerPanel.MaxMessage] characters, and the picture row
 * stops at nine — the same nine the upload endpoint takes. The website's publish form used to stop
 * at 500 characters, but that was the feed form and the API accepts longer bodies (an 1832-character
 * feed posts fine), so a draft is trimmed to the composer's own ceiling rather than to a guess about
 * a stricter reply limit. If the server does refuse a reply for length, its own message is shown.
 */
private object ComposerBudget {
    const val Message = ComposerPanel.MaxMessage
    const val Images = 9
}

private object ComposerPanel {
    /**
     * The field's ceiling. The old form stopped at 500, but the server takes much longer bodies —
     * an 1832-character feed posts fine — so the sheet allows a long post and the template importer
     * writes into it.
     */
    const val MaxMessage = 2000

    /** The panel's side inset; the field keeps the same margin, so a wider panel widens it too. */
    val SideInset = 10.dp

    /** Inset between the capsule action and the window bottom when keyboard is hidden. */
    val BottomInset = 30.dp

    /** The same gap while the sheet sits on the keyboard, tightly hugging the IME top edge. */
    val KeyboardBottomInset = 4.dp

    /**
     * How much of the keyboard's travel the foot gap spends easing from [BottomInset] to
     * [KeyboardBottomInset]. The gap is a continuous function of the IME inset, so the panel's
     * foot keeps moving while the keyboard leaves instead of settling first and growing after.
     */
    val KeyboardGapRange = 80.dp

    /** 顶栏工具行高度，与 OverlayBottomSheet 默认头部一致。 */
    val ToolbarHeight = 50.dp

    /** Height of the close capsule and the overflow circle: 155px. */
    val ToolbarButtonHeight = 40.dp

    /** 工具栏与输入框之间的间距。 */
    val ToolbarToBodyGap = 8.dp

    /** The list-row radius the template uses for its squircle cards. */
    val EditorRadius = 20.dp

    /** 输入框最小保留两行正文加上底部字数统计栏。 */
    val MinEditorHeight = 76.dp

    /** Height for inline topic and @ mention pickers inside the sheet, including 8dp top gap. */
    val PickerHeight = 260.dp

    val ToolsHeight = 36.dp
    val ToolsGap = 8.dp
    val ActionGap = 8.dp

    /** Height of the capsule action: 171px. */
    val ActionHeight = 44.dp

    /** The toolbar buttons' rim: 0.5 alpha over 2dp, as the template measured it. */
    val ToolbarButtonStroke = MaterialStrokeParams(
        edgeAlpha = 0.5f,
        edgeWidth = 2.dp,
        shadowFadeIn = 0.03f,
    )

    /** `couiColorPrimary` measured on the live capsule: #1A8CFE at the top, #3198FF at the bottom. */
    val ActionGradient = listOf(Color(0xFF1A8CFE), Color(0xFF3198FF))

    /** The dark-mode toolbar fill: 12% white over the dark panel. */
    val ToolbarFillDark = Color(0x20FFFFFF)

    /** The light-mode halo round a toolbar button: dark, deepest below the button. */
    val ToolbarHaloLight = Shadow(
        radius = 16.dp,
        color = Color.Black,
        offset = DpOffset(0.dp, 6.dp),
        alpha = 0.12f,
    )

    /** The dark-mode halo: the same geometry in faint white. */
    val ToolbarHaloDark = Shadow(
        radius = 16.dp,
        color = Color.White,
        offset = DpOffset(0.dp, 6.dp),
        alpha = 0.05f,
    )

    /** The capsule's 1dp edge light: white at both ends, clear across the middle. */
    val ActionEdgeGradient = listOf(
        Color.White.copy(alpha = 0.18f),
        Color.Transparent,
        Color.White.copy(alpha = 0.15f),
    )
}

/**
 * The two toolbar buttons' shared dress. Light mode has no fill of its own — the capsule reads the
 * panel underneath — and carries a dark halo that is deepest under its bottom edge; dark mode
 * swaps in a 12% white fill and a faint light halo. The halo never paints inside the capsule, so it
 * is drawn with the capsule cut out: a plain gradient started at the bottom edge left a hard line
 * across the button's foot.
 */
@Composable
private fun PanelToolbarButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val isDark = COUITheme.colorScheme.background.luminance() < 0.5f
    val fill = if (isDark) ComposerPanel.ToolbarFillDark else Color.Transparent
    val halo = if (isDark) ComposerPanel.ToolbarHaloDark else ComposerPanel.ToolbarHaloLight
    val capsuleShape = rememberCapsuleShape()
    Box {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    val capsule = Path().apply {
                        addOutline(capsuleShape.createOutline(size, layoutDirection, this@drawWithContent))
                    }
                    clipPath(capsule, ClipOp.Difference) { this@drawWithContent.drawContent() }
                }
                .dropShadow(capsuleShape, halo),
        )
        Box(
            modifier = Modifier
                .clip(capsuleShape)
                .background(fill)
                .materialShadowEdge(
                    stroke = ComposerPanel.ToolbarButtonStroke,
                    edgeStyle = GradientStrokeStyle.EDGE_STYLE_1,
                    shadowStyle = InnerShadowStyle.SHADOW_STYLE_1,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/** The capsule close button in the panel toolbar: 60x40dp, full radius. */
@Composable
private fun CloseCapsule(onClick: () -> Unit) {
    PanelToolbarButton(onClick = onClick) {
        Box(
            modifier = Modifier
                .height(ComposerPanel.ToolbarButtonHeight)
                // 16dp a side keeps the capsule at the native 60dp for a two-character label.
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "关闭",
                style = trimmedLineHeight,
                fontSize = 14.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = COUITheme.colorScheme.onBackground,
            )
        }
    }
}

/** The circular overflow button in the panel toolbar: a 40dp circle with three dots. */
@Composable
private fun OverflowButton(onClick: () -> Unit) {
    val ink = COUITheme.colorScheme.onBackground
    PanelToolbarButton(onClick = onClick) {
        Box(
            modifier = Modifier
                .size(ComposerPanel.ToolbarButtonHeight)
                .semantics { contentDescription = "更多" },
            contentAlignment = Alignment.Center,
        ) {
            OverflowDots(ink)
        }
    }
}

/** The three stacked dots of the overflow button: 3.5dp wide, 17.5dp tall. */
@Composable
private fun OverflowDots(ink: Color) {
    Canvas(modifier = Modifier.size(width = 3.5.dp, height = 17.5.dp)) {
        val radius = size.width / 2f
        val pitch = (size.height - size.width) / 2f
        repeat(3) { index ->
            drawCircle(
                color = ink,
                radius = radius,
                center = Offset(size.width / 2f, radius + pitch * index),
            )
        }
    }
}

/**
 * The capsule call-to-action: 44dp tall, full radius, filled with the ColorOS 17 primary gradient.
 * A disabled capsule keeps its shape and fades, so the action stays where the thumb expects it.
 */
@Composable
private fun ActionCapsule(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val capsuleShape = rememberCapsuleShape()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ComposerPanel.ActionHeight)
            // The fade has to wrap the fill as well as the label, so it is the outermost layer:
            // applied after the background it would only wash out the text.
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(capsuleShape)
            .background(Brush.verticalGradient(ComposerPanel.ActionGradient))
            // The native capsule is lit along its top and bottom edge only, fading across the middle.
            .border(
                BorderStroke(1.dp, Brush.verticalGradient(ComposerPanel.ActionEdgeGradient)),
                capsuleShape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = trimmedLineHeight,
            fontSize = 16.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

/**
 * The library's line-height style keeps the full font box, which renders taller than the panel's
 * measured line boxes. Every text slot here is pinned to its measured height, so the trimmed style
 * keeps the glyphs centred inside them.
 */
private val trimmedLineHeight: TextStyle = TextStyle(
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
)

@Composable
private fun ToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 36.dp,
    iconSize: Dp = 22.dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // Quick press-in, then a springy release that overshoots past 1 before settling.
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = if (pressed) {
            tween(durationMillis = 70)
        } else {
            spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)
        },
        label = "toolbarIconPressScale",
    )
    Box(
        modifier = modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .squircleSurface(
                color = if (selected) COUITheme.colorScheme.secondaryContainer else Color.Unspecified,
                cornerRadius = 8.dp,
            )
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = icon,
            animationSpec = tween(180),
            label = "toolbarIconSwap",
        ) { currentIcon ->
            Icon(
                currentIcon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = if (selected) {
                    COUITheme.colorScheme.onSecondaryContainer
                } else {
                    COUITheme.colorScheme.onSurfaceVariantSummary
                },
            )
        }
    }
}

@Composable
internal fun EmojiPanel(modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val tabs = remember { EmojiSections.map { ChipTabData(it.label) } }
    var section by remember { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth()) {
        ChipTabGroup(
            tabs = tabs,
            selectedIndex = section,
            onSelectedChange = { section = it },
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
        ) {
            EmojiSections[section].emojis.chunked(7).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (code, file) ->
                        Box(
                            Modifier
                                .weight(1f)
                                .padding(vertical = 5.dp)
                                .combinedClickable(onClick = { onPick(code) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = "file:///android_asset/emojis/$file",
                                contentDescription = code,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** The legacy picture captcha: a 4-character code next to the image the server just drew. */
@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun CaptchaDialog(
    bytes: ByteArray,
    code: String,
    onCodeChange: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    OverlayAlertDialog(
        buttonColors = appDialogButtonColors(),
        show = true,
        title = "验证码",
        summary = "输入图片里的四个字符，验证通过后继续发布。",
        cancelText = "取消",
        confirmText = "验证并继续",
        onCancel = onCancel,
        onConfirm = onConfirm,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = bytes,
                contentDescription = "验证码",
                modifier = Modifier.weight(1f).height(64.dp),
            )
            Spacer(Modifier.width(12.dp))
            TextField(
                value = code,
                onValueChange = onCodeChange,
                modifier = Modifier.weight(1f),
                label = "验证码",
                maxCount = 4,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            )
        }
    }
}


/**
 * 谁可以看: the two scopes the official publish form accepts. `publish_status` is derived from the
 * picked scope in the repository, so the sheet only carries the choice.
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun VisibilityDialog(
    onlySelf: Boolean,
    onPick: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(show = true, title = "谁可以看", onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            VisibilityOption(
                icon = COUIIcons.Community,
                title = "所有人",
                selected = !onlySelf,
                onClick = { onPick(false) },
            )
            VisibilityOption(
                icon = COUIIcons.Lock,
                title = "仅自己",
                selected = onlySelf,
                onClick = { onPick(true) },
            )
        }
    }
}

@Composable
private fun VisibilityOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(rememberSquircleShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, Modifier.weight(1f), style = COUITheme.textStyles.body1)
        if (selected) {
            Icon(
                COUIIcons.Ok,
                contentDescription = "已选择",
                modifier = Modifier.size(20.dp),
                tint = COUITheme.colorScheme.primary,
            )
        }
    }
}

/**
 * 导入草稿箱内容: the draft box as a list to pick from.
 *
 * Each row says where the draft was written, because importing is deliberately about leaving that
 * place: the words and pictures come over, the target does not. The newest draft is at the top, so
 * the one just put aside is the one under the finger.
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun DraftPickerDialog(
    drafts: List<Draft>,
    onPick: (Draft) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(show = true, title = "导入草稿箱内容", onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            drafts.forEach { draft ->
                DraftPickerRow(draft = draft, onClick = { onPick(draft) })
            }
        }
    }
}

@Composable
private fun DraftPickerRow(draft: Draft, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(rememberSquircleShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (draft.images.isNotEmpty()) {
            AsyncImage(
                model = File(draft.images.first().path),
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(rememberSquircleShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                draft.preview,
                style = COUITheme.textStyles.body2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append(draft.label)
                    if (draft.images.isNotEmpty()) append(" · ${draft.images.size} 张图")
                    append(" · ${fromToday(draft.updatedAt / 1000)}")
                },
                style = COUITheme.textStyles.footnote1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class ComposerSubPanel {
    Emoji,
    Topic,
    Mention,
}

private data class MentionCandidate(
    val uid: String,
    val username: String,
    val avatar: String,
    val subtitle: String,
)

private const val TOPIC_CATEGORIES_URL = "/v6/page/dataList?url=V11_VERTICAL_TOPIC&title=话题&page=1"
private const val FOLLOWED_TOPICS_URL = "#/topic/userFollowTagList"

@Composable
private fun InlinePickerPanel(
    modifier: Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    searchLabel: String,
    loading: Boolean,
    errorMessage: String?,
    isEmpty: Boolean,
    emptyHint: String,
    headerContent: @Composable () -> Unit = {},
    itemsContent: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = searchLabel,
            singleLine = true,
        )
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            headerContent()
            when {
                loading && isEmpty -> {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator()
                    }
                }
                errorMessage != null && isEmpty -> {
                    Text(
                        errorMessage,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        textAlign = TextAlign.Center,
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                isEmpty -> {
                    Text(
                        emptyHint,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        textAlign = TextAlign.Center,
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                else -> itemsContent()
            }
        }
    }
}

@Composable
private fun InlinePickerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(rememberSquircleShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = COUITheme.textStyles.body2,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TopicInlinePanel(
    modifier: Modifier,
    currentTopicTitle: String,
    cachedRecommended: List<Entity>?,
    onLoadedRecommended: (List<Entity>) -> Unit,
    onPick: (title: String, id: String) -> Unit,
    onClear: () -> Unit,
) {
    val app = LocalApp.current
    var query by remember { mutableStateOf("") }
    var recommended by remember { mutableStateOf(cachedRecommended.orEmpty()) }
    var recommendedLoading by remember { mutableStateOf(cachedRecommended == null) }
    var searchResults by remember { mutableStateOf<List<Entity>>(emptyList()) }
    var searchLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cachedRecommended == null) {
        if (cachedRecommended != null) {
            recommended = cachedRecommended
            recommendedLoading = false
            return@LaunchedEffect
        }
        recommendedLoading = true
        errorMessage = null
        try {
            val loaded = coroutineScope {
                val followedJob = async {
                    if (app.session.isLogin) {
                        runCatching {
                            app.repository.dataList(
                                url = FOLLOWED_TOPICS_URL,
                                title = "我关注的话题",
                                page = 1,
                                firstItem = null,
                                lastItem = null,
                            )
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
                val hotJob = async {
                    runCatching {
                        val cats = app.repository.listFromUrl(TOPIC_CATEGORIES_URL).firstOrNull()?.entities.orEmpty()
                        val firstUrl = cats.firstOrNull()?.url.orEmpty()
                        if (firstUrl.isNotEmpty()) {
                            app.repository.dataList(
                                url = firstUrl,
                                title = cats.firstOrNull()?.title.orEmpty(),
                                page = 1,
                                firstItem = null,
                                lastItem = null,
                            )
                        } else {
                            emptyList()
                        }
                    }.getOrDefault(emptyList())
                }
                val merged = (followedJob.await() + hotJob.await())
                    .flatMap { item ->
                        if (item.entityType == "topic") listOf(item)
                        else item.entities.filter { it.entityType == "topic" }
                    }
                    .filter { it.title.isNotEmpty() }
                val seen = HashSet<String>()
                merged.filter { seen.add(it.title) }
            }
            recommended = loaded
            onLoadedRecommended(loaded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = ApiFailure.from(e).message
        } finally {
            recommendedLoading = false
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim().removeSurrounding("#")
        if (trimmed.isEmpty()) {
            searchResults = emptyList()
            searchLoading = false
            errorMessage = null
            return@LaunchedEffect
        }
        searchLoading = true
        errorMessage = null
        delay(260)
        try {
            searchResults = app.repository.search(
                type = "feedTopic",
                feedType = "all",
                sort = "none",
                searchValue = trimmed,
                isStrict = 0,
                pageType = null,
                pageParam = null,
                page = 1,
                firstItem = null,
                lastItem = null,
            ).filter { it.entityType == "topic" && it.title.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = ApiFailure.from(e).message
        } finally {
            searchLoading = false
        }
    }

    val trimmedQuery = query.trim().removeSurrounding("#")
    val isSearching = trimmedQuery.isNotEmpty()
    val topics = if (isSearching) searchResults else recommended
    val loading = if (isSearching) searchLoading else recommendedLoading

    InlinePickerPanel(
        modifier = modifier,
        query = query,
        onQueryChange = { query = it },
        searchLabel = "搜索话题",
        loading = loading,
        errorMessage = errorMessage,
        isEmpty = topics.isEmpty() && !isSearching && currentTopicTitle.isEmpty(),
        emptyHint = "输入关键词搜索话题",
        headerContent = {
            if (currentTopicTitle.isNotEmpty()) {
                InlinePickerActionRow(
                    icon = COUIIcons.Close,
                    text = "清除当前话题 (#$currentTopicTitle#)",
                    tint = COUITheme.colorScheme.onSurfaceVariantSummary,
                    onClick = onClear,
                )
            }
            if (isSearching && topics.none { it.title.equals(trimmedQuery, ignoreCase = true) }) {
                InlinePickerActionRow(
                    icon = AppIcons.Tag,
                    text = "直接使用话题 #$trimmedQuery#",
                    tint = COUITheme.colorScheme.primary,
                    onClick = { onPick(trimmedQuery, "") },
                )
            }
        },
    ) {
        topics.forEach { topic ->
            val selected = topic.title == currentTopicTitle
            val topicId = topic.id.ifEmpty { topic.entityId }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(rememberSquircleShape(12.dp))
                    .clickable { onPick(topic.title, topicId) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (topic.logo.isNotEmpty()) {
                    NetworkImage(
                        topic.logo,
                        Modifier.size(34.dp).clip(rememberSquircleShape(8.dp)),
                        contentDescription = topic.title,
                    )
                } else {
                    Box(
                        Modifier
                            .size(34.dp)
                            .squircleSurface(
                                color = COUITheme.colorScheme.secondaryContainer,
                                cornerRadius = 8.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            AppIcons.Tag,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = COUITheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        topic.title,
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        topic.hotNumTxt.takeIf { it.isNotEmpty() }?.let { "${it}热度" },
                        topic.commentNumTxt.takeIf { it.isNotEmpty() }?.let { "${it}讨论" },
                    ).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            style = COUITheme.textStyles.footnote1,
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        COUIIcons.Ok,
                        contentDescription = "已选择",
                        modifier = Modifier.size(18.dp),
                        tint = COUITheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MentionInlinePanel(
    modifier: Modifier,
    cachedRecommended: List<MentionCandidate>?,
    onLoadedRecommended: (List<MentionCandidate>) -> Unit,
    onPick: (username: String) -> Unit,
) {
    val app = LocalApp.current
    var query by remember { mutableStateOf("") }
    var recommended by remember { mutableStateOf(cachedRecommended.orEmpty()) }
    var recommendedLoading by remember { mutableStateOf(cachedRecommended == null) }
    var searchResults by remember { mutableStateOf<List<MentionCandidate>>(emptyList()) }
    var searchLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cachedRecommended == null) {
        if (cachedRecommended != null) {
            recommended = cachedRecommended
            recommendedLoading = false
            return@LaunchedEffect
        }
        recommendedLoading = true
        errorMessage = null
        try {
            val loaded = if (app.session.isLogin) {
                app.repository.userList("/v6/user/followList", app.session.uid, null, 1, null, null)
                    .mapNotNull(::toMentionCandidate)
                    .distinctBy { it.username }
            } else {
                emptyList()
            }
            recommended = loaded
            onLoadedRecommended(loaded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = ApiFailure.from(e).message
        } finally {
            recommendedLoading = false
        }
    }

    LaunchedEffect(query) {
        val trimmed = query.trim().removePrefix("@")
        if (trimmed.isEmpty()) {
            searchResults = emptyList()
            searchLoading = false
            errorMessage = null
            return@LaunchedEffect
        }
        searchLoading = true
        errorMessage = null
        delay(260)
        try {
            searchResults = app.repository.search(
                type = "user",
                feedType = "all",
                sort = "none",
                searchValue = trimmed,
                isStrict = 0,
                pageType = null,
                pageParam = null,
                page = 1,
                firstItem = null,
                lastItem = null,
            ).mapNotNull(::toMentionCandidate).distinctBy { it.username }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = ApiFailure.from(e).message
        } finally {
            searchLoading = false
        }
    }

    val trimmedQuery = query.trim().removePrefix("@")
    val isSearching = trimmedQuery.isNotEmpty()
    val users = if (isSearching) searchResults else recommended
    val loading = if (isSearching) searchLoading else recommendedLoading

    InlinePickerPanel(
        modifier = modifier,
        query = query,
        onQueryChange = { query = it },
        searchLabel = "搜索用户",
        loading = loading,
        errorMessage = errorMessage,
        isEmpty = users.isEmpty() && !isSearching,
        emptyHint = if (app.session.isLogin) "暂无关注用户，可输入昵称搜索" else "输入用户昵称搜索",
        headerContent = {
            if (isSearching && users.none { it.username.equals(trimmedQuery, ignoreCase = true) }) {
                InlinePickerActionRow(
                    icon = AppIcons.AlternateEmail,
                    text = "直接提及 @$trimmedQuery",
                    tint = COUITheme.colorScheme.primary,
                    onClick = { onPick(trimmedQuery) },
                )
            }
        },
    ) {
        users.forEach { user ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(rememberSquircleShape(12.dp))
                    .clickable { onPick(user.username) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NetworkImage(
                    user.avatar,
                    Modifier.size(34.dp).clip(CircleShape),
                    contentDescription = user.username,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        user.username,
                        style = COUITheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (user.subtitle.isNotEmpty()) {
                        Text(
                            user.subtitle,
                            style = COUITheme.textStyles.footnote1,
                            color = COUITheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun toMentionCandidate(item: Entity): MentionCandidate? {
    val nested = item.obj("fUserInfo") ?: item.obj("userInfo")
    val username = if (nested != null) {
        nested.string("username").ifEmpty { item.string("fusername") }
    } else {
        item.username
    }
    if (username.isEmpty()) return null
    val avatar = if (nested != null) {
        nested.string("userAvatar").ifEmpty { item.string("fUserAvatar") }
    } else {
        item.userAvatar
    }
    val uid = if (nested != null) {
        nested.string("uid").ifEmpty { item.contactUid }
    } else {
        item.uid
    }
    val fans = nested?.string("fans").orEmpty().ifEmpty { item.string("fans") }
    val bio = nested?.string("bio").orEmpty().ifEmpty { item.string("bio") }.trim()
    val subtitle = when {
        fans.isNotEmpty() -> "${fans}粉丝"
        bio.isNotEmpty() -> bio
        else -> ""
    }
    return MentionCandidate(uid = uid, username = username, avatar = avatar, subtitle = subtitle)
}

private fun DraftImage.toSelectedImage(): SelectedImage {
    val liveVideo = if (
        liveVideoPath.isNotEmpty() &&
        liveVideoName.isNotEmpty() &&
        liveVideoMd5.isNotEmpty() &&
        File(liveVideoPath).isFile
    ) {
        LivePhotoVideo(liveVideoPath, liveVideoName, liveVideoMd5)
    } else {
        null
    }
    return SelectedImage(
        path = path,
        model = OssUploadModel(
            name = name,
            resolution = resolution,
            md5 = md5,
            livePhotoVideo = if (liveVideo != null && livePhotoEnabled) liveVideo.name else "",
        ),
        liveVideo = liveVideo,
        livePhotoEnabled = liveVideo != null && livePhotoEnabled,
    )
}

private fun SelectedImage.toDraftImage(): DraftImage = DraftImage(
    path = path,
    name = model.name,
    resolution = model.resolution,
    md5 = model.md5,
    liveVideoPath = liveVideo?.path.orEmpty(),
    liveVideoName = liveVideo?.name.orEmpty(),
    liveVideoMd5 = liveVideo?.md5.orEmpty(),
    livePhotoEnabled = livePhotoEnabled,
)
