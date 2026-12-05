package app.awavenue.c001apk.ui.feed.detail

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.awavenue.c001apk.BuildConfig
import app.awavenue.c001apk.data.BlacklistStore
import app.awavenue.c001apk.data.CoolapkRepository
import app.awavenue.c001apk.data.Protocol
import app.awavenue.c001apk.model.Entity
import app.awavenue.c001apk.network.ApiFailure
import app.awavenue.c001apk.network.ApiFailureKind
import app.awavenue.c001apk.ui.LocalApp
import app.awavenue.c001apk.ui.common.AppIcons
import app.awavenue.c001apk.ui.common.TopBarIconButton
import app.awavenue.c001apk.ui.common.appDialogButtonColors
import app.awavenue.c001apk.ui.common.glassSource
import app.awavenue.c001apk.ui.common.rememberGlassBackdrop
import app.awavenue.c001apk.ui.common.toast
import app.awavenue.c001apk.ui.feed.FooterStatus
import app.awavenue.c001apk.ui.feed.ListStatus
import app.awavenue.c001apk.ui.feed.ReplyCard
import app.awavenue.c001apk.ui.feed.reply.InlineReplyBar
import app.awavenue.c001apk.ui.feed.reply.insertTokenInDraft
import app.awavenue.c001apk.ui.feed.reply.InlineReplyTarget
import app.awavenue.c001apk.ui.feed.reply.mergeUploadedPictures
import app.awavenue.c001apk.ui.nav.LocalNavigator
import app.awavenue.c001apk.ui.nav.Route
import app.awavenue.c001apk.ui.nav.rememberPageListState
import app.awavenue.c001apk.ui.nav.rememberPageScrollBehavior
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InfiniteProgressIndicator
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ChevronBackward
import io.github.suqi8.coui.kmp.overlay.OverlayAlertDialog
import io.github.suqi8.coui.kmp.overlay.OverlayLoadingDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The most pictures one reply may carry, the same nine the upload endpoint takes. */
private const val MaxReplyPictures = 9

/** The field's ceiling; the server takes far longer bodies than the old 500-character form did. */
private const val MaxReplyLength = 2000

/**
 * The answers to one reply, as a page of its own. [id] is the reply being listed and [replyId] the
 * feed it belongs to.
 *
 * The Flutter page injects the origin reply as its first row and reads the title from that
 * entity's reply count. A caller that holds the [origin] entity does the same here; one that does
 * not lists the answers alone and the title counts what has been loaded so far.
 */
@Composable
fun Reply2ReplyScreen(id: String, replyId: String, originUid: String = "", origin: Entity? = null) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel = viewModel(key = "reply2reply-$id") {
        Reply2ReplyViewModel(id, origin, app.repository, app.blacklist)
    }
    val listState = rememberPageListState("reply2reply")
    BindScrollToTop(listState)
    val scrollBehavior = rememberPageScrollBehavior("reply2reply")
    val backdrop = rememberGlassBackdrop()
    val density = LocalDensity.current

    var replyTarget by remember(id) { mutableStateOf<InlineReplyTarget?>(null) }
    var draft by remember(id) { mutableStateOf(TextFieldValue("")) }
    var pictures by remember(id) { mutableStateOf<List<SelectedImage>>(emptyList()) }
    var emojiOpen by remember(id) { mutableStateOf(false) }
    var sending by remember(id) { mutableStateOf(false) }
    var progress by remember(id) { mutableStateOf<String?>(null) }
    var focusTick by remember(id) { mutableIntStateOf(0) }
    var bottomStackPx by remember(id) { mutableIntStateOf(0) }
    var captchaImage by remember(id) { mutableStateOf<ByteArray?>(null) }
    var captchaCode by remember(id) { mutableStateOf("") }

    val composerFocus = remember { FocusRequester() }
    val editorInteraction = remember { MutableInteractionSource() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    LaunchedEffect(viewModel.notice) {
        viewModel.notice?.let {
            context.toast(it)
            viewModel.notice = null
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }

    val pickImages = rememberImagePicker(
        onLoading = { progress = it },
        onPicked = { picked ->
            val room = (MaxReplyPictures - pictures.size).coerceAtLeast(0)
            if (picked.size > room) context.toast("最多选择 $MaxReplyPictures 张图片")
            pictures = pictures + picked.take(room)
        },
    )

    fun toggleEmoji() {
        if (emojiOpen) {
            emojiOpen = false
            runCatching { composerFocus.requestFocus() }
            keyboard?.show()
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
            emojiOpen = true
        }
    }

    fun insertEmoji(code: String) {
        val next = insertTokenInDraft(draft, code, MaxReplyLength)
        if (next == null) {
            context.toast("最多 $MaxReplyLength 字")
        } else {
            draft = next
        }
    }

    /** Uploads the pictures, posts the reply, then reloads the thread so the new row is the server's. */
    suspend fun send() {
        if (sending) return
        val text = draft.text.trim()
        if (text.isEmpty()) return
        sending = true
        var stage = "发表回复"
        try {
            val targetId = replyTarget?.id ?: origin?.id?.ifEmpty { id } ?: id
            var pic = ""
            if (pictures.isNotEmpty()) {
                stage = "上传图片"
                progress = "正在上传图片"
                val uploaded = OssUpload.upload(
                    repository = app.repository,
                    images = pictures,
                    feedType = "feed",
                    onProgress = { index, total -> progress = "正在上传图片 $index/$total" },
                )
                pic = mergeUploadedPictures(pictures, uploaded).joinToString(",")
            }
            progress = "正在发布"
            val fields = mutableListOf(
                "message" to text,
                "replyAndForward" to "0",
                "pic" to pic,
            )
            val result = app.repository.postReply(targetId, "reply", fields, emptyList())
            progress = null
            if (result.message.isNotEmpty()) {
                context.toast(result.message)
            } else {
                context.toast("回复成功")
                draft = TextFieldValue("")
                pictures = emptyList()
                replyTarget = null
                emojiOpen = false
                focusManager.clearFocus()
                viewModel.load()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = ApiFailure.from(e)
            if (BuildConfig.DEBUG) Log.w("Reply2Reply", "send failed stage=$stage kind=${failure.kind}", e)
            progress = null
            if (failure.kind == ApiFailureKind.Captcha) {
                val bytes = runCatching { app.repository.captchaImage() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    captchaImage = bytes
                } else {
                    context.toast("无法获取验证码")
                }
            } else {
                context.toast(failure.message)
            }
        } finally {
            sending = false
            progress = null
        }
    }

    // The keyboard lifts the composer by itself; the list only has to stay clear of the stack's
    // own height, which is measured rather than guessed so a grown field never hides the last row.
    val imeBottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val keyboardGapProgress = (imeBottom / 80.dp).coerceIn(0f, 1f)
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() } *
        (1f - keyboardGapProgress)
    val composerBottomPadding = 10.dp + navBottom
    val listBottomPadding = with(density) {
        val measured = bottomStackPx.toDp()
        if (measured > 0.dp) measured + 8.dp else 96.dp + navBottom
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        edgeToEdge = true,
        topBar = {
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                SmallTopAppBar(
                    title = "共 ${origin?.replyNum ?: viewModel.replies.size} 回复",
                    gradientGlass = true,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = { navigator.pop() }) {
                            Icon(COUIIcons.ChevronBackward, contentDescription = "返回")
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            // The list records the backdrop; the bar samples it. They have to stay siblings: a bar
            // that samples the layer it is being recorded into makes the render tree its own
            // ancestor, and RenderThread overflows its stack walking it.
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                    Reply2ReplyContent(
                        viewModel = viewModel,
                        replyId = replyId,
                        originUid = originUid,
                        origin = origin,
                        listState = listState,
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = listBottomPadding,
                        ),
                        nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                        onReply = { rid, username ->
                            replyTarget = InlineReplyTarget(id = rid, username = username)
                            emojiOpen = false
                            focusTick += 1
                        },
                    )
                }

                if (app.session.isLogin) {
                    // No bed under the bar: its own surface fades to translucent at the top edge so
                    // the list stays immersive behind the capsule and the capsule can blur it.
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        InlineReplyBar(
                            draft = draft,
                            onDraftChange = { next ->
                                draft = if (next.text.length <= MaxReplyLength) {
                                    next
                                } else {
                                    next.copy(text = next.text.take(MaxReplyLength))
                                }
                            },
                            target = replyTarget,
                            onClearTarget = { replyTarget = null },
                            pictures = pictures,
                            onRemovePicture = { index -> pictures = pictures.filterIndexed { i, _ -> i != index } },
                            onPickImage = {
                                if (pictures.size >= MaxReplyPictures) {
                                    context.toast("最多 $MaxReplyPictures 张图片")
                                } else {
                                    emojiOpen = false
                                    keyboard?.hide()
                                    pickImages()
                                }
                            },
                            emojiOpen = emojiOpen,
                            onToggleEmoji = { toggleEmoji() },
                            onPickEmoji = { insertEmoji(it) },
                            sending = sending,
                            onSend = { scope.launch { send() } },
                            focusRequester = composerFocus,
                            focusTick = focusTick,
                            interactionSource = editorInteraction,
                            panelBackground = COUITheme.colorScheme.surface,
                            bottomPadding = composerBottomPadding,
                            modifier = Modifier.onSizeChanged { bottomStackPx = it.height },
                            backdrop = backdrop,
                        )
                    }
                }
            }
        }
    }

    // The emoji drawer is the one thing back closes before it leaves the page.
    BackHandler(enabled = emojiOpen) {
        emojiOpen = false
        runCatching { composerFocus.requestFocus() }
    }

    OverlayLoadingDialog(show = progress != null, text = progress)

    captchaImage?.let { bytes ->
        ReplyCaptchaDialog(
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
                            send()
                        } else {
                            context.toast(result)
                            val next = runCatching { app.repository.captchaImage() }.getOrNull()
                            if (next != null && next.isNotEmpty()) captchaImage = next
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        context.toast(ApiFailure.from(e).message)
                    }
                }
            },
        )
    }
}

@Composable
private fun Reply2ReplyContent(
    viewModel: Reply2ReplyViewModel,
    replyId: String,
    originUid: String,
    origin: Entity?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection? = null,
    onReply: (replyId: String, username: String) -> Unit,
) {
    val navigator = LocalNavigator.current
    when (val status = viewModel.status) {
        ListStatus.Loading -> Box(
            Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            InfiniteProgressIndicator()
        }

        ListStatus.Empty -> Box(
            Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = "暂无内容",
                actionText = "刷新",
                onActionClick = { viewModel.load() },
            )
        }

        is ListStatus.Error -> Box(
            Modifier.fillMaxSize().padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = status.message,
                actionText = "重试",
                onActionClick = { viewModel.load() },
            )
        }

        ListStatus.Content -> LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier),
            contentPadding = contentPadding,
        ) {
            itemsIndexed(
                viewModel.replies,
                key = { index, reply ->
                    reply.entityId.takeIf { it.isNotEmpty() }?.let { "r:$it" } ?: "reply2reply-$index"
                },
                contentType = { _, _ -> "reply" },
            ) { index, reply ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                ) {
                    ReplyCard(
                        reply = reply,
                        onOpenFeed = {
                            navigator.push(
                                Route.Web(reply.url.ifEmpty { "${Protocol.URL_COOLAPK}/feed/$replyId" }),
                            )
                        },
                        isReply2Reply = true,
                        isTopReply = origin != null && index == 0,
                        uid = originUid.ifEmpty { null },
                        onBlock = viewModel::onBlock,
                        onDelete = viewModel::onDelete,
                        onLike = viewModel::onLike,
                        onReply = { rid, username, _ -> onReply(rid, username) },
                    )
                }
            }
            item(contentType = "footer") {
                // A short list never leaves "near the end", so the scroll trigger alone
                // would leave this footer spinning; reaching it asks for the next page.
                LaunchedEffect(viewModel.replies) { viewModel.loadMore() }
                Reply2ReplyFooter(viewModel.footer, viewModel::retryFooter)
            }
        }
    }
}

@Composable
private fun Reply2ReplyFooter(status: FooterStatus, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        when (status) {
            FooterStatus.Idle, FooterStatus.Loading -> InfiniteProgressIndicator()
            FooterStatus.End -> Unit
            is FooterStatus.Filtered -> TextButton(
                text = "已过滤 ${status.count} 条，点击继续加载",
                onClick = onRetry,
            )
            is FooterStatus.Error -> TextButton(text = "${status.message}，点击重试", onClick = onRetry)
        }
    }
}

/**
 * The legacy picture captcha: a 4-character code beside the image the server just drew. Answering
 * it validates the session and then posts the reply that was held back.
 */
@Composable
private fun ReplyCaptchaDialog(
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
            coil3.compose.AsyncImage(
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
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Ascii),
            )
        }
    }
}

/** Collects one reply's answers; paging follows every other list in the client. */
private class Reply2ReplyViewModel(
    private val id: String,
    private val origin: Entity?,
    private val repository: CoolapkRepository,
    private val blacklist: BlacklistStore,
) : ViewModel() {

    var replies by mutableStateOf<List<Entity>>(emptyList())
        private set
    var status by mutableStateOf<ListStatus>(ListStatus.Loading)
        private set
    var footer by mutableStateOf<FooterStatus>(FooterStatus.Idle)
        private set
    var notice by mutableStateOf<String?>(null)

    private var page = 1
    private var firstItem: String? = null
    private var lastItem: String? = null
    private var isEnd = false
    private var isLoading = false

    init {
        load()
    }

    fun load() {
        if (isLoading) return
        page = 1
        firstItem = null
        lastItem = null
        isEnd = false
        status = ListStatus.Loading
        footer = FooterStatus.Idle
        fetch(refresh = true)
    }

    fun loadMore() {
        if (isLoading || isEnd || status != ListStatus.Content) return
        fetch(refresh = false)
    }

    fun retryFooter() {
        isEnd = false
        loadMore()
    }

    private fun fetch(refresh: Boolean) {
        if (isLoading) return
        isLoading = true
        val requestPage = if (refresh) 1 else page
        if (!refresh) footer = FooterStatus.Loading
        viewModelScope.launch {
            try {
                val rows = repository.replyToReply(
                    id = id,
                    page = requestPage,
                    firstItem = if (refresh) null else firstItem,
                    lastItem = if (refresh) null else lastItem,
                ).filterNot { blacklist.isUserBlocked(it.uid) }
                if (rows.isEmpty()) {
                    isEnd = true
                    when {
                        // Upstream still shows the origin reply when it has no answers yet.
                        refresh && origin != null -> {
                            replies = listOf(origin)
                            status = ListStatus.Content
                            footer = FooterStatus.End
                        }
                        refresh -> {
                            replies = emptyList()
                            status = ListStatus.Empty
                        }
                        else -> footer = FooterStatus.End
                    }
                } else {
                    if (refresh) {
                        page = 1
                        firstItem = null
                        lastItem = null
                    }
                    firstItem = firstItem ?: rows.first().id
                    lastItem = rows.last().id
                    val merged = if (refresh) listOfNotNull(origin) + rows else replies + rows
                    val seen = HashSet<String>()
                    replies = merged.filter { it.entityId.isEmpty() || seen.add(it.entityId) }
                    status = ListStatus.Content
                    footer = FooterStatus.Idle
                    page = requestPage + 1
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w("Reply2Reply", "page $requestPage failed", e)
                val message = ApiFailure.from(e).message
                when {
                    refresh -> status = ListStatus.Error(message)
                    else -> {
                        isEnd = true
                        footer = FooterStatus.Error(message)
                    }
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun onBlock(uid: String, id: String?) {
        if (uid.isEmpty()) return
        blacklist.blockUser(uid)
        replies = replies.filterNot { it.uid == uid }
    }

    fun onDelete(id: String, fid: String?) {
        viewModelScope.launch {
            try {
                val result = repository.deleteReply(id)
                if (result.message.isNotEmpty()) {
                    notice = result.message
                    return@launch
                }
                replies = replies.filterNot { it.id == id }
                if (result.count.isNotEmpty()) notice = result.count
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = ApiFailure.from(e).message
            }
        }
    }

    fun onLike(id: String, liked: Boolean) {
        viewModelScope.launch {
            try {
                val result = repository.like(id, liked, isFeed = false)
                if (result.message.isNotEmpty()) {
                    notice = result.message
                    return@launch
                }
                replies = replies.map {
                    if (it.id == id) it.withLike(result.count, liked) else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = ApiFailure.from(e).message
            }
        }
    }
}

private fun Entity.withLike(count: String, currentlyLiked: Boolean): Entity {
    val action = JsonObject(
        (userAction?.json ?: JsonObject(emptyMap())) + ("like" to JsonPrimitive(if (currentlyLiked) "0" else "1")),
    )
    return Entity(JsonObject(json + ("likenum" to JsonPrimitive(count)) + ("userAction" to action)))
}
