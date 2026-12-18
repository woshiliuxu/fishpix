package com.fishpix.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import com.fishpix.app.AppContainer
import com.fishpix.app.BuildConfig
import com.fishpix.app.data.Comment
import com.fishpix.app.data.ChatMessage
import com.fishpix.app.data.FishPiLinkTarget
import com.fishpix.app.data.FishPiLinks
import com.fishpix.app.data.ThemeMode
import com.fishpix.app.state.BreezemoonViewModel
import com.fishpix.app.state.CommentViewModel
import com.fishpix.app.state.ConversationViewModel
import com.fishpix.app.state.ArticleComposerViewModel
import com.fishpix.app.state.FollowUiState
import com.fishpix.app.state.FollowViewModel
import com.fishpix.app.state.InteractionUiState
import com.fishpix.app.state.ConversationUiState
import com.fishpix.app.state.BreezemoonUiState
import com.fishpix.app.state.CommentUiState
import com.fishpix.app.state.InteractionViewModel
import com.fishpix.app.state.UpdateViewModel
import com.fishpix.app.state.AlertViewModel
import com.fishpix.app.state.AppTab
import com.fishpix.app.state.AppViewModelFactory
import com.fishpix.app.state.ArticleType
import com.fishpix.app.state.ArticleUiState
import com.fishpix.app.state.ArticleViewModel
import com.fishpix.app.state.AuthUiState
import com.fishpix.app.state.AuthViewModel
import com.fishpix.app.state.ChatAttachment
import com.fishpix.app.state.ChatUiState
import com.fishpix.app.state.ChatViewModel
import com.fishpix.app.state.EmojiUiState
import com.fishpix.app.state.EmojiViewModel
import com.fishpix.app.state.MineSection
import com.fishpix.app.state.MyContentUiState
import com.fishpix.app.state.MyContentViewModel
import com.fishpix.app.state.NotificationCategory
import com.fishpix.app.state.NotificationUiState
import com.fishpix.app.state.NotificationViewModel
import com.fishpix.app.state.ProfileUiState
import com.fishpix.app.state.ProfileViewModel
import com.fishpix.app.state.RefreshFeedback
import com.fishpix.app.state.ShellUiState
import com.fishpix.app.state.ShellViewModel
import com.fishpix.app.state.UserProfileUiState
import com.fishpix.app.state.UserProfileViewModel
import com.fishpix.app.state.UserSection
import coil.compose.AsyncImage
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonLayout
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioTopBar
import io.github.neoruaa.glasmio.ui.GlasmioTopBarStyle

/** 顶栏工具行高度。 */
private val TopBarBandHeight = 54.dp
/** 分类栏（文章 / 通知）高度，固定在顶栏玻璃带里。 */
private val PinnedTabsHeight = 46.dp
/** 文章搜索框高度，同样固定在顶栏玻璃带里。 */
private val SearchFieldHeight = 48.dp
/** 渐进模糊向下淡出的距离。 */
private val TopBarFadeZone = 28.dp
/** 底栏占位：导航胶囊高度 + 上下边距。 */
private val BottomBarReserve = 96.dp
/** 聊天输入栏占位：胶囊 + 上下边距。 */
private val ComposerReserve = 76.dp
/** 发帖页底部玻璃胶囊（取消 / 发布）占位，不跟键盘走。 */
private val ComposerActionReserve = 72.dp
/** 输入面板顶部话题行的占位高度：11.5sp 字数 + 上下 7dp + 分隔线。 */
private val TopicRowReserve = 34.dp
/**
 * 聊天列表最后一条与输入面板顶边的固定留白。
 *
 * 底部占位改成按面板实测高度算之后，键盘收起 / 弹起两种状态的这个间距就是同一个值，
 * 不会再出现「收起时离得远、弹起时贴得近」。
 */
private val ChatBottomGap = 14.dp

/** 聊天一次最多发几张图。 */
private const val MaxChatImages = 9

/**
 * 拍照的落地文件。
 *
 * 走 `cache/photo` + FileProvider：相机应用拿到的是我们授权的 content:// 地址，
 * 不需要任何存储权限，也不需要声明 CAMERA（拍照的是系统相机这个独立应用）。
 */
private fun newPhotoUri(context: android.content.Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "photo").apply { mkdirs() }
    val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

/** 聊天输入栏下方内嵌面板的高度下限。实际高度跟随键盘（见 `panelHeight`）。 */
private val MinPanelHeight = 296.dp

/** 输入栏下方那块面板当前显示什么。 */
private enum class ComposerPanel { None, Actions, Emoji }

/** 系统栏与键盘的内边距，采样层与玻璃层共用同一份。 */
private data class ShellInsets(
    val statusBar: Dp,
    val navBar: Dp,
    val ime: Dp,
) {
    /** 键盘弹起时 ime 内边距会超过导航栏内边距。 */
    val imeVisible: Boolean get() = ime > navBar

    /** 底部让位：键盘开了用键盘高度，否则用导航栏高度。 */
    val bottom: Dp get() = if (ime > navBar) ime else navBar
}

/**
 * App 根：Glasmio 主题 + backdrop，五个 ViewModel，登录页与主壳，以及分级系统返回栈。
 *
 * ## 玻璃为什么之前完全看不见
 *
 * Glasmio 的玻璃是**采样式**的：每个 GlassSurface 把背后那层像素录下来做模糊 + 折射 + 高光。
 * 之前用的是 `GlasmioBackdropHost(sampledColor = ...)` 重载——它把采样层填成**一块纯色**，
 * 再加上页面内容全都放在 `overlayContent` 里、没有任何 `layerBackdrop` 标记，
 * 于是玻璃在原理上就采不到东西：把纯色做模糊，结果还是那块纯色。
 *
 * ## 现在的结构
 *
 * `sampledContent` 放**可滚动的页面内容**（宿主内部已包 `layerBackdrop`），
 * `overlayContent` 只放**玻璃控件**（顶栏 / 底栏 / 输入栏）。内容用 contentPadding
 * 留出栏位，滚动时真正滑到玻璃底下被模糊——这就是 demo 里那层「模糊遮罩」。
 *
 * 铁律：玻璃控件绝不放进 `sampledContent`，否则 backdrop 会递归采样自己。
 *
 * ## 顶栏玻璃带必须从屏幕最顶端开始
 *
 * 之前玻璃带外面套了 `statusBarsPadding()`，于是**状态栏那一截没有模糊**，
 * 看起来像渲染漏了一块。现在玻璃带的高度 = 状态栏 + 工具行（+ 分类栏）+ 淡出区，
 * 从 y=0 开始铺满，状态栏区域同样被模糊。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FishPiApp(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val authViewModel: AuthViewModel = viewModel(factory = factory)
    val articleViewModel: ArticleViewModel = viewModel(factory = factory)
    val chatViewModel: ChatViewModel = viewModel(factory = factory)
    val profileViewModel: ProfileViewModel = viewModel(factory = factory)
    val notificationViewModel: NotificationViewModel = viewModel(factory = factory)
    val shellViewModel: ShellViewModel = viewModel(factory = factory)
    val emojiViewModel: EmojiViewModel = viewModel(factory = factory)
    val userProfileViewModel: UserProfileViewModel = viewModel(factory = factory)
    val myContentViewModel: MyContentViewModel = viewModel(factory = factory)
    val alertViewModel: AlertViewModel = viewModel(factory = factory)

    // ── P0-2 ~ P0-11 的新 ViewModel ──
    val commentViewModel: CommentViewModel = viewModel(factory = factory)
    val interactionViewModel: InteractionViewModel = viewModel(factory = factory)
    val composerViewModel: ArticleComposerViewModel = viewModel(factory = factory)
    val followViewModel: FollowViewModel = viewModel(factory = factory)
    val conversationViewModel: ConversationViewModel = viewModel(factory = factory)
    val breezemoonViewModel: BreezemoonViewModel = viewModel(factory = factory)
    val updateViewModel: UpdateViewModel = viewModel(factory = factory)

    val commentState by commentViewModel.state.collectAsState()
    val interactionState by interactionViewModel.state.collectAsState()
    val composerState by composerViewModel.state.collectAsState()
    val followState by followViewModel.state.collectAsState()
    val conversationState by conversationViewModel.state.collectAsState()
    val breezemoonState by breezemoonViewModel.state.collectAsState()
    val updateState by updateViewModel.state.collectAsState()

    val authState by authViewModel.state.collectAsState()
    val articleState by articleViewModel.state.collectAsState()
    val chatState by chatViewModel.state.collectAsState()
    val profileState by profileViewModel.state.collectAsState()
    val notificationState by notificationViewModel.state.collectAsState()
    val shellState by shellViewModel.state.collectAsState()
    val emojiState by emojiViewModel.state.collectAsState()
    val userProfileState by userProfileViewModel.state.collectAsState()
    val myContentState by myContentViewModel.state.collectAsState()
    val alertState by alertViewModel.alert.collectAsState()

    // ⚠️ 「登录页是否可见」绝对不能用 rememberSaveable 存成布尔值。
    // 进程被回收后恢复时，SavedState 会把上次的 true 还原出来，于是已登录用户
    // 冷启动会先画一帧登录页、再被 LaunchedEffect 改回来——就是那个闪一下。
    //
    // 现在只保存两个事实：用户主动点了「去登录」，以及是否已经进过主壳。
    // 可见性由它们 + 登录态推导，任何组合下都不会先画错一帧：
    //   已登录                  → 不显示
    //   未登录、没进过主壳       → 显示（冷启动该登录）
    //   未登录、点过「游客浏览」  → 不显示（hasEnteredShell 已为 true）
    //   点「去登录」/ 会话失效    → 显示
    var loginRequested by rememberSaveable { mutableStateOf(false) }
    // 只有真正进过主壳，登录页的返回才回主壳；冷启动未登录时按返回直接退出。
    var hasEnteredShell by rememberSaveable { mutableStateOf(false) }
    val loginVisible = loginRequested || (!authState.isLoggedIn && !hasEnteredShell)
    // 记录是否曾登录成功：区分「游客主动浏览」与「会话在使用中失效」。
    var wasLoggedIn by rememberSaveable { mutableStateOf(authState.isLoggedIn) }
    val detailOpen = articleState.selectedArticleId != null || articleState.detail != null
    // 点进文章就立刻切顶栏（返回 + 右侧占位），别等正文到了才撤掉列表右上角按钮——那一下会右闪。
    val detailChrome = detailOpen || !articleState.openingArticleId.isNullOrBlank()
    // 评论头像等从「详情内」打开个人页时，个人页必须盖在详情之上；
    // 从个人页再进文章时则详情盖回来。靠这个开关决定绘制与返回优先级。
    var profileAboveDetail by remember { mutableStateOf(false) }
    // 个人页盖在详情上时，顶栏/返回/胶囊都归个人页，不能再当「详情态」。
    val profileCoveringDetail = profileAboveDetail && shellState.viewingUser != null
    val effectiveDetailChrome = detailChrome && !profileCoveringDetail
    // 聊天室正在翻历史时为 true：底部导航收起，只留输入栏。
    // 再点当前 Tab 滚到底：用户自己下滑让底栏出来后再点即可，不要强制常显。
    var chatHistoryMode by remember { mutableStateOf(false) }
    // 翻历史时累计的未读条数：ChatScreen 上报，玻璃层据此决定「回到底部」圆钮的显隐。
    var chatUnseenCount by remember { mutableIntStateOf(0) }
    // 圆钮 / 再点聊天室 Tab：+1 后 ChatScreen 接住并真正滚到底。
    var chatScrollToBottom by remember { mutableIntStateOf(0) }
    // 再点文章 Tab：列表滚回顶部；刷新走 articleViewModel.loadArticles(force=true)。
    var articleScrollToTop by remember { mutableIntStateOf(0) }
    // 输入栏下方那块内嵌面板（功能菜单 / 表情）。同一时刻只开一个，再点同一个是收起。
    // 不用 Dialog 式弹窗：弹窗在独立窗口里，只能盖住输入栏，没法把它顶起来。
    var composerPanel by remember { mutableStateOf(ComposerPanel.None) }
    // 记录见过的最高的键盘高度，面板高度跟它对齐，键盘 ↔ 面板切换时输入栏不跳。
    var imeHeight by remember { mutableStateOf(0.dp) }
    // 「修改话题」面板；提交成功后按 topicRevision 自动收起。
    var topicEditVisible by remember { mutableStateOf(false) }
    var phraseManagerVisible by remember { mutableStateOf(false) }
    var lastTopicRevision by remember { mutableStateOf(0L) }

    // ── P0-2 长按消息菜单 / P0-3 红包 ──
    var messageActionTarget by remember { mutableStateOf<MessageMenuTarget?>(null) }
    /** 聊天室长按「表态」选中的消息；与文章/评论表态共用底部表情条。 */
    var chatReactionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    // 撤回二次确认：点「撤回」后先弹确认框（confirm 标记），再真正发请求。
    var revokeConfirmTarget by remember { mutableStateOf<ChatMessage?>(null) }
    // 剪贴板复制结果提示。
    var copiedHint by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current
    val appScope = rememberCoroutineScope()

    // ── P0-4 评论输入弹层 / P0-5 表态选择 ──
    var commentsAutoFocus by remember { mutableStateOf(false) }
    // 独立评论弹层：「看评论」打开，关闭后正文位置不动。
    var commentsOverlayVisible by remember { mutableStateOf(false) }
    /** 表态选择目标：null=文章本身；非空=对应评论。空串哨兵不行，用可空区分。 */
    var commentReactionTarget by remember { mutableStateOf<Comment?>(null) }
    var reactionPickerVisible by remember { mutableStateOf(false) }
    // 详情悬浮胶囊「评论」跳转信号：+1 让详情页滚到评论区。
    var commentsJumpTick by remember { mutableIntStateOf(0) }
    /** 文章感谢二次确认（不可撤销，扣 15 积分）。 */
    var thankArticleConfirmVisible by remember { mutableStateOf(false) }
    var rewardArticleConfirmVisible by remember { mutableStateOf(false) }
    // 文章详情胶囊：上滑阅读隐藏，下滑再出。
    var detailCapsuleVisible by remember { mutableStateOf(true) }
    // 阅读沉浸：向下滑隐藏系统状态栏，向上滑 / 回顶恢复。
    var detailStatusBarHidden by remember { mutableStateOf(false) }
    // 发帖插图：选图时记下正文光标，上传成功后插回原位。
    var composerImageCursor by remember { mutableIntStateOf(-1) }
    var composerFullscreen by remember { mutableStateOf(false) }
    val composerImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { composerViewModel.uploadAndInsertImage(it, composerImageCursor) }
    }
    // 更新下载要状态栏进度：先要通知权限，再启动前台服务。
    val updateNotificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            updateViewModel.downloadUpdate()
        } else {
            copiedHint = "请允许通知权限，才能在状态栏查看下载进度"
        }
    }
    LaunchedEffect(shellState.composerVisible) {
        if (!shellState.composerVisible) composerFullscreen = false
    }
    // P0-11 关于页盖在设置页上（应用内注册入口已关掉，改走官网）。
    var aboutVisible by remember { mutableStateOf(false) }
    // 外链安全确认：确认后再交给系统浏览器。
    var pendingExternalUrl by remember { mutableStateOf<String?>(null) }
    // 各页面刷新结果统一借轻提示展示：已刷新 / 刷新失败：原因。
    LaunchedEffect(Unit) {
        RefreshFeedback.hints.collect { copiedHint = it }
    }

    // P1：签到 / 领奖结果借「已复制」同款轻提示展示。
    LaunchedEffect(profileState.checkinMessage) {
        profileState.checkinMessage?.let { message ->
            copiedHint = message
            profileViewModel.clearCheckinMessage()
        }
    }

    // 话题改成功（revision 变了）就把面板收起；失败留着面板显示原因。
    LaunchedEffect(chatState.topicRevision) {
        if (chatState.topicRevision > lastTopicRevision) {
            lastTopicRevision = chatState.topicRevision
            if (topicEditVisible) topicEditVisible = false
        }
    }

    // 表情快照跟随登录账号：退出或切号先清空内存与磁盘，避免串号。
    LaunchedEffect(authState.isLoggedIn, authState.userName) {
        emojiViewModel.onSessionChanged(authState.isLoggedIn, authState.userName)
    }

    // 亮屏 / 切回前台：通知聊天室连接立刻探活或跳过退避重连。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) chatViewModel.onAppForeground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        chatViewModel.start(container.session)
        profileViewModel.start(container.session)
        notificationViewModel.start(container.session)
        // 通知 / 私信两条长连接挂在它上面，登录后自动连、退出即断。
        alertViewModel.start(container.session)
        // 私信未读数随 messages 频道信号刷新（P0-8）。
        conversationViewModel.start(container.session)
        // 每次打开检查更新，静默失败（P0-11）。
        updateViewModel.checkOnStartup(BuildConfig.VERSION_NAME)
    }
    LaunchedEffect(authState.isLoggedIn) {
        if (authState.isLoggedIn) {
            loginRequested = false
            hasEnteredShell = true
            wasLoggedIn = true
            shellViewModel.selectTab(AppTab.Chat)
            // P1：登录后查一次昨日活跃度奖励（「我的」页签到卡展示领取入口）。
            profileViewModel.loadYesterdayReward()
        } else if (wasLoggedIn) {
            // 401 续期失败 / 主动退出：清掉设置与私信详情，落到文章页，再回登录。
            // 以前退出后仍停在聊天室 tab，关掉登录页就「自己进聊天室」了。
            wasLoggedIn = false
            shellViewModel.closeSettings()
            conversationViewModel.closeConversation()
            shellViewModel.selectTab(AppTab.Articles)
            loginRequested = true
        }
    }
    LaunchedEffect(detailOpen) {
        if (detailOpen) {
            detailCapsuleVisible = true
        } else {
            detailStatusBarHidden = false
        }
    }
    // 沉浸阅读：只在文章详情本身（没盖个人页 / 没开评论、分享、确认弹窗、键盘）时隐藏状态栏。
    val immersiveStatusBar = detailOpen && detailStatusBarHidden && !profileCoveringDetail &&
        !commentsOverlayVisible && !thankArticleConfirmVisible &&
        !rewardArticleConfirmVisible && !reactionPickerVisible && !aboutVisible &&
        !shellState.composerVisible
    val hostContext = LocalContext.current
    val hostView = androidx.compose.ui.platform.LocalView.current
    val hostWindow = remember(hostContext) { (hostContext as? android.app.Activity)?.window }
    LaunchedEffect(immersiveStatusBar) {
        val window = hostWindow ?: return@LaunchedEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, hostView)
        if (immersiveStatusBar) {
            controller.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            hostWindow?.let { window ->
                androidx.core.view.WindowCompat.getInsetsController(window, hostView)
                    .show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            }
        }
    }
    // ── P0-4 / P0-5：详情打开时绑定评论与互动，关闭时清空评论状态 ──
    LaunchedEffect(articleState.selectedArticleId) {
        val id = articleState.selectedArticleId
        if (id != null) {
            commentViewModel.open(id)
        } else {
            commentsOverlayVisible = false
            commentsAutoFocus = false
            commentViewModel.close()
        }
    }
    // 互动状态跟着「详情」走，而不是只跟着 id 走一次：
    // 进详情会先吃磁盘缓存（里面可能是点赞前的旧 interactions），随后网络新鲜详情到了，
    // 这里必须再 bind 一次，否则已点的赞会显示成未点、还能再点。
    LaunchedEffect(articleState.selectedArticleId, articleState.detail?.interactions) {
        val id = articleState.selectedArticleId ?: return@LaunchedEffect
        interactionViewModel.bind(id, articleState.detail?.interactions)
    }
    // ── 私信是底部 tab：切过去拉一次会话列表 ──
    LaunchedEffect(shellState.tab) {
        if (shellState.tab == AppTab.Messages) conversationViewModel.refreshConversations()
    }
    // 自己头像给私信气泡右侧用。
    LaunchedEffect(profileState.profile?.userAvatarUrl) {
        profileState.profile?.userAvatarUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { conversationViewModel.setMyAvatarUrl(it) }
    }
    // 清风明月是聊天室的子页面，打开时才拉数据。
    LaunchedEffect(shellState.breezemoonVisible) {
        if (shellState.breezemoonVisible) breezemoonViewModel.load()
    }
    // ── P0-6：发帖页每次打开都是干净草稿；从草稿/编辑进入时保留已装好的状态 ──
    LaunchedEffect(shellState.composerVisible) {
        if (shellState.composerVisible) composerViewModel.resetIfNeeded()
    }
    // ── P0-7：个人页资料加载完就查一次关注状态 ──
    LaunchedEffect(userProfileState.profile?.id) {
        userProfileState.profile?.id?.takeIf { it.isNotBlank() }?.let { followViewModel.queryState(it) }
    }
    // 人已经在对应页时横幅没意义：私信 tab 看列表/会话都会自己刷新，通知页同理。
    LaunchedEffect(shellState.tab) {
        alertViewModel.setSuppressPmAlerts(shellState.tab == AppTab.Messages)
    }
    LaunchedEffect(alertState?.id, shellState.tab) {
        val current = alertState ?: return@LaunchedEffect
        val alreadyThere = when {
            current.peerId != null -> shellState.tab == AppTab.Messages
            current.target == AppTab.Notifications -> shellState.tab == AppTab.Notifications
            else -> false
        }
        if (alreadyThere) alertViewModel.dismiss(current.id)
    }

    // 分级返回栈：Compose 的 BackHandler 后注册者优先，故按 低 → 高 排列。
    // 顺序必须严格按**视觉层级**来：先最底层的 tab，再搜索，再个人页 / 我的内容，
    // 最后才是盖在所有东西之上的文章详情。
    //
    // ⚠️ 之前把详情排在个人页前面，导致「个人页 → 文章详情」时：第一次返回先被
    // 个人页的 handler 吃掉（关掉了被详情盖住的个人页，屏幕上什么都没变，看着像没反应），
    // 第二次才关详情，于是直接落回聊天室。详情必须最后注册、最优先响应。
    // 私信会话详情是 tab 内状态，不是 shell 子页：系统返回必须先关会话，
    // 否则会被下面「非聊天室 tab → 回聊天室」吃掉，再也回不到私信列表。
    val pmDetailOpen = conversationState.activePeerId != null
    // 通知是从私信铃铛进的整页，返回应回私信列表，不要被「非聊天室→聊天室」吃掉。
    BackHandler(enabled = !loginVisible && shellState.tab == AppTab.Notifications && !detailOpen) {
        shellViewModel.selectTab(AppTab.Messages)
    }
    BackHandler(
        enabled = !loginVisible &&
            shellState.tab != AppTab.Chat &&
            shellState.tab != AppTab.Notifications &&
            !pmDetailOpen,
    ) {
        shellViewModel.selectTab(AppTab.Chat)
    }
    BackHandler(enabled = !loginVisible && shellState.searchVisible) {
        shellViewModel.toggleSearch()
    }
    BackHandler(enabled = !loginVisible && shellState.viewingUser != null && !profileCoveringDetail) {
        shellViewModel.closeUser()
        profileAboveDetail = false
    }
    BackHandler(enabled = !loginVisible && shellState.viewingMine != null) {
        shellViewModel.closeMine()
    }
    BackHandler(enabled = !loginVisible && shellState.viewingMySection != null) {
        shellViewModel.closeMySection()
    }
    BackHandler(enabled = !loginVisible && shellState.settingsVisible) {
        shellViewModel.closeSettings()
    }
    // 注册在 settings 之后、详情之前：在私信 tab 打开会话时优先关会话回列表。
    BackHandler(enabled = !loginVisible && pmDetailOpen && !detailOpen && !shellState.settingsVisible) {
        conversationViewModel.closeConversation()
    }
    // 个人页盖在详情上时关掉详情 handler，让后面注册的 profileCovering 优先。
    BackHandler(enabled = !loginVisible && effectiveDetailChrome) {
        articleViewModel.closeDetail()
    }
    // 详情内点头像打开的个人页：后注册，返回先关个人页，文章仍在下面。
    BackHandler(enabled = !loginVisible && profileCoveringDetail) {
        shellViewModel.closeUser()
        profileAboveDetail = false
    }
    // ── P0-6/8/9/11 新子页：注册在详情之后，详情开着时（盖在它们上面）返回先关详情 ──
    BackHandler(
        enabled = !loginVisible && aboutVisible && !detailOpen,
    ) { aboutVisible = false }
    BackHandler(
        enabled = !loginVisible && shellState.composerVisible && composerFullscreen && !detailOpen,
    ) { composerFullscreen = false }
    BackHandler(
        enabled = !loginVisible && shellState.composerVisible && !composerFullscreen && !detailOpen,
    ) { shellViewModel.setComposerVisible(false) }
    BackHandler(
        enabled = !loginVisible && shellState.breezemoonVisible && !detailOpen,
    ) { shellViewModel.setBreezemoonVisible(false) }
    BackHandler(enabled = loginVisible && hasEnteredShell) {
        loginRequested = false
    }
    // 打开某人的个人页 / 我的内容某个入口时同步触发对应 ViewModel 的加载。
    LaunchedEffect(shellState.viewingUser) {
        val user = shellState.viewingUser
        if (user == null) {
            profileAboveDetail = false
        } else {
            userProfileViewModel.open(user)
        }
    }
    LaunchedEffect(shellState.viewingMine) {
        shellState.viewingMine?.let { myContentViewModel.open(it) }
    }
    // 「我的动态」分区页：进来先按该分区拉一页，切到别的入口再拉别的。
    LaunchedEffect(shellState.viewingMySection) {
        shellState.viewingMySection?.let { profileViewModel.loadMySection(it) }
    }
    // 「我的动态」的分区列表改为点入口时才加载（见下面 viewingMySection 的 effect），
    // 不再在这里预热文章分区。

    // 主题偏好持久化：跟随系统时读系统当前设置，否则强制浅 / 深。
    val systemDark = isSystemInDarkTheme()
    val dark = when (shellState.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    FishPiTheme(isDark = dark, quality = shellState.renderQuality) {
        if (loginVisible) {
            LoginScreen(
                state = authState,
                onLogin = { name, password, mfaCode ->
                    authViewModel.login(name, password, mfaCode)
                },
                onGuest = {
                    hasEnteredShell = true
                    loginRequested = false
                    shellViewModel.selectTab(AppTab.Articles)
                },
                onClearError = { authViewModel.clearError() },
                onSwitchAccount = { userName ->
                    if (authViewModel.switchAccount(userName)) {
                        loginRequested = false
                        hasEnteredShell = true
                        conversationViewModel.closeConversation()
                        shellViewModel.selectTab(AppTab.Chat)
                    }
                },
                modifier = modifier.fillMaxSize(),
            )
            // 应用内注册页暂不挂入口（未接人机验证）；登录页「去网页注册」打开官网。
            return@FishPiTheme
        }

        val insets = ShellInsets(
            // 用「忽略可见性」的高度：详情页沉浸阅读隐藏状态栏时，正文/顶栏不能跟着跳一下。
            statusBar = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
            navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ime = WindowInsets.ime.asPaddingValues().calculateBottomPadding(),
        )
        // 外部链接（GitHub Release 页等）直接交给系统浏览器。
        val context = LocalContext.current
        fun openInBrowser(url: String) {
            runCatching {
                context.startActivity(
                    android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        Uri.parse(url),
                    ),
                )
            }
        }
        // 别人的个人页 / 我的内容列表 / 我的动态分区页盖在主壳之上：整页，没有分类栏和搜索框。
        // 发帖 / 关于 / 清风明月都按整页子页处理（都带返回栏、都收起底部导航）；私信是底部 tab。
        val subPageOpen = shellState.viewingUser != null ||
            shellState.viewingMine != null ||
            shellState.viewingMySection != null ||
            shellState.settingsVisible ||
            shellState.composerVisible ||
            shellState.breezemoonVisible ||
            aboutVisible
        val tabsVisible = when (shellState.tab) {
            // 文章详情是全局叠层：从通知点进帖子时同样要藏分类栏，不然 5 个 tab 会压在详情顶上。
            AppTab.Articles, AppTab.Notifications -> !detailChrome && !subPageOpen
            else -> false
        }
        val searchVisible = shellState.searchVisible &&
            shellState.tab == AppTab.Articles && !detailChrome && !subPageOpen
        val top = insets.statusBar + TopBarBandHeight +
            (if (tabsVisible) PinnedTabsHeight else 0.dp) +
            (if (searchVisible) SearchFieldHeight else 0.dp) + TopBarFadeZone
        // 应用内提示横幅贴着顶栏玻璃带下沿滑出（不含淡出区，否则会压在内容上）。
        val alertTop = insets.statusBar + TopBarBandHeight +
            (if (tabsVisible) PinnedTabsHeight else 0.dp) +
            (if (searchVisible) SearchFieldHeight else 0.dp) + 8.dp
        val chatComposer = shellState.tab == AppTab.Chat &&
            !chatState.requiresLogin && !subPageOpen
        // 子页 / 文章详情 / 私信详情没有底部导航栏，别再为他们预留一整条导航高度。
        // 聊天翻历史时导航收起，底部只留输入栏那一份空间。
        val pmDetailOpenForPad = conversationState.activePeerId != null
        val navBarVisible = !subPageOpen && !detailChrome && !pmDetailOpenForPad &&
            shellState.tab != AppTab.Notifications &&
            !(shellState.tab == AppTab.Chat && chatHistoryMode)
        // 输入面板 / 导航胶囊的真实高度：底部留白按实测值算。
        // 之前用固定常量（ComposerReserve 76 + TopicRowReserve 34 + BottomBarReserve 96），
        // 常量与真实高度差多少，最后一条消息离面板的距离就差多少；键盘收起（要留导航）
        // 和弹起（不留导航）差的是那一整条，看起来就是「两个间距不一样」。
        val density = LocalDensity.current
        var composerHeightPx by remember { mutableIntStateOf(0) }
        var panelHeightPx by remember { mutableIntStateOf(0) }
        var navBarHeightPx by remember { mutableIntStateOf(0) }
        val composerHeight = with(density) { composerHeightPx.toDp() }
        val navBarHeight = with(density) { navBarHeightPx.toDp() }
        // 首帧还没测到的兜底：话题行在面板内部，高度得算进输入栏那一份。
        val topicReserve = if (chatState.topic.isNotBlank()) TopicRowReserve else 0.dp
        val composerBand = if (composerHeightPx > 0) composerHeight else ComposerReserve + topicReserve
        val navBarBand = if (navBarHeightPx > 0) navBarHeight else BottomBarReserve

        // 面板高度取「见过的最高键盘高度」，下限 296dp：
        // 键盘高度本来就随输入法/语言变，取最大值才能保证面板里的网格不会被压成两行。
        val panelHeight = if (imeHeight > 0.dp) imeHeight.coerceAtLeast(MinPanelHeight) else MinPanelHeight
        // 功能菜单是内容高度、表情面板是键盘高度，面板区实际多高只能实测。
        val panelBand = if (panelHeightPx > 0) with(density) { panelHeightPx.toDp() } else panelHeight
        val panelOpen = composerPanel != ComposerPanel.None && chatComposer &&
            shellState.tab == AppTab.Chat
        /**
         * 记录「键盘是弹着的」这个状态**上一次**的值。
         *
         * 只关心 0→1 这个边沿（用户真的把键盘叫出来了），不能对 `insets.ime` 的每一次变化都反应：
         * 点「+」时我们先 `hide()` 键盘，键盘收起有 ~200ms 动画，这段时间 `ime` 仍在从大到小变化，
         * 若拿 `imeVisible` 当下判断，就会把刚打开的面板又关掉——这就是「点了加号/表情，键盘收起来了
         * 但面板不弹」的真正原因。
         */
        var keyboardWasVisible by remember { mutableStateOf(false) }
        LaunchedEffect(insets.ime) {
            if (insets.ime > imeHeight) imeHeight = insets.ime
        }
        LaunchedEffect(insets.imeVisible) {
            if (insets.imeVisible && !keyboardWasVisible && composerPanel != ComposerPanel.None) {
                composerPanel = ComposerPanel.None
            }
            keyboardWasVisible = insets.imeVisible
        }
        // 面板展开时聊天列表要让位：底部留白变了，视口变短，但 LazyColumn 不会自己重算贴底，
        // 结果就是「面板盖住最后几条」。这里补一次贴底（只在用户本来就在底部时，不打断翻历史）。
        LaunchedEffect(panelOpen) {
            if (panelOpen && chatUnseenCount == 0) chatScrollToBottom++
        }
        // 面板打开时把键盘收掉，否则面板会被键盘压在最底下（位置正好重叠）。
        val keyboard = LocalSoftwareKeyboardController.current
        val togglePanel: (ComposerPanel) -> Unit = { panel ->
            when {
                // 收起：不主动弹键盘。返回键、选完图片、点输入框都走这里。
                panel == ComposerPanel.None -> composerPanel = ComposerPanel.None
                // 再点同一个按钮：收起面板并切回键盘，和输入法来回切换的习惯一致。
                composerPanel == panel -> {
                    composerPanel = ComposerPanel.None
                    keyboard?.show()
                }
                else -> {
                    keyboard?.hide()
                    composerPanel = panel
                    if (panel == ComposerPanel.Emoji) emojiViewModel.load()
                }
            }
        }

        val bottom = insets.bottom + when {
            chatComposer -> composerBand + ChatBottomGap +
                if (panelOpen) panelBand else if (insets.imeVisible || !navBarVisible) 0.dp else navBarBand
            navBarVisible -> navBarBand
            else -> 24.dp
        }
        // 打开个人页 / 我的内容时顺手关掉浮层，避免叠在一起。
        val openUser: (String) -> Unit = { userName ->
            shellViewModel.setOnlineSheetVisible(false)
            composerPanel = ComposerPanel.None
            // 详情开着时个人页要盖上来；从个人页再进文章会由 openArticle 清掉这个标记。
            if (detailChrome) profileAboveDetail = true
            shellViewModel.openUser(userName)
        }
        val openArticle: (String) -> Unit = { articleId ->
            profileAboveDetail = false
            articleViewModel.openArticle(articleId)
        }
        fun handleContentLink(raw: String) {
            when (val target = FishPiLinks.resolve(raw)) {
                is FishPiLinkTarget.Article -> openArticle(target.articleId)
                is FishPiLinkTarget.Member -> openUser(target.userName)
                is FishPiLinkTarget.Breezemoon -> {
                    // 清风明月是聊天室子页：先切到聊天室再打开，避免从文章栈进不去。
                    if (shellState.tab != AppTab.Chat) {
                        shellViewModel.selectTab(AppTab.Chat)
                    }
                    shellViewModel.setBreezemoonVisible(true)
                }
                is FishPiLinkTarget.SiteBrowser -> openInBrowser(target.url)
                is FishPiLinkTarget.External -> pendingExternalUrl = target.url
            }
        }

        GlasmioBackdropHost(
            modifier = modifier.fillMaxSize(),
            sampledContent = {
                // 采样层：页面内容。背景铺库默认分组色，卡片浮在它上面。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fishPiBackdropColor()),
                ) {
                    // 主壳始终留在组合里，子页只作为整页叠加层盖在上面。
                    // 之前用 when 把 ShellContent 整个替换掉，ChatScreen / ArticleScreen
                    // 离开组合后 rememberLazyListState / rememberPagerState 被丢弃，
                    // 返回时聊天被贴底、文章滚动位置归零。
                    ShellContent(
                        authState = authState,
                        articleState = articleState,
                        chatState = chatState,
                        profileState = profileState,
                        notificationState = notificationState,
                        conversationState = conversationState,
                        breezemoonState = breezemoonState,
                        shellState = shellState,
                        contentPadding = PaddingValues(top = top, bottom = bottom),
                        // 私信列表顶距含淡出区，避免首行被顶栏模糊遮住。
                        listContentPadding = PaddingValues(
                            top = insets.statusBar + TopBarBandHeight + TopBarFadeZone + 8.dp,
                            bottom = bottom,
                        ),
                        imeInset = insets.ime,
                        topBarInset = insets.statusBar + TopBarBandHeight,
                        onShowLogin = { loginRequested = true },
                        onLogout = {
                            shellViewModel.closeSettings()
                            conversationViewModel.closeConversation()
                            shellViewModel.selectTab(AppTab.Articles)
                            authViewModel.logout()
                            loginRequested = true
                        },
                        onOpenUser = openUser,
                        onOpenArticle = openArticle,
                        onOpenLink = { handleContentLink(it) },
                        onOpenMine = { shellViewModel.openMine(it) },
                        articleViewModel = articleViewModel,
                        chatViewModel = chatViewModel,
                        profileViewModel = profileViewModel,
                        notificationViewModel = notificationViewModel,
                        shellViewModel = shellViewModel,
                        conversationViewModel = conversationViewModel,
                        breezemoonViewModel = breezemoonViewModel,
                        emojiViewModel = emojiViewModel,
                        emojiState = emojiState,
                        onChatHistoryModeChange = { chatHistoryMode = it },
                        onChatUnseenChange = { chatUnseenCount = it },
                        chatScrollToBottomToken = chatScrollToBottom,
                        articleScrollToTopToken = articleScrollToTop,
                        onLongPressMessage = { target -> messageActionTarget = target },
                        onAtUser = { userName -> chatViewModel.atUser(userName) },
                        onOpenRedPacket = { message ->
                            chatViewModel.openRedPacket(message.id, authState.userName)
                        },
                        onComposeArticle = { shellViewModel.setComposerVisible(true) },
                    )
                    // ── P0-6 发帖：从文章页浮动按钮进，整页子层 ──
                    // 底栏不用 insets.bottom（它跟键盘走），否则一点输入框整页就被顶飞。
                    if (shellState.composerVisible) {
                        ArticleComposerScreen(
                            state = composerState,
                            contentPadding = PaddingValues(
                                top = top,
                                bottom = insets.navBar +
                                    if (composerFullscreen) 16.dp else ComposerActionReserve,
                            ),
                            fullscreen = composerFullscreen,
                            onFullscreenChange = { composerFullscreen = it },
                            onUpdate = { composerViewModel.update(it) },
                            onInsertMarkdown = { prefix, suffix, cursor ->
                                composerViewModel.insertMarkdown(prefix, suffix, cursor)
                            },
                            onPickImage = { cursor ->
                                composerImageCursor = cursor
                                composerImagePicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly,
                                    ),
                                )
                            },
                            onPublished = { articleId ->
                                shellViewModel.setComposerVisible(false)
                                openArticle(articleId)
                            },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // ── 清风明月：整页叠层（从聊天室右上角那颗风字钮进），不是底部 tab ──
                    if (shellState.breezemoonVisible) {
                        BreezemoonScreen(
                            state = breezemoonState,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onRetry = { breezemoonViewModel.load(force = true) },
                            onLoadMore = { breezemoonViewModel.loadMore() },
                            onComposerVisible = { breezemoonViewModel.setComposerVisible(it) },
                            onPost = { breezemoonViewModel.post(it) },
                            onOpenUser = openUser,
                            onOpenLink = { handleContentLink(it) },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // 个人页默认画在详情之下（个人页→文章时详情盖上来）。
                    // 从详情评论头像进来时 profileCoveringDetail=true，改到详情之后再画。
                    if (shellState.viewingUser != null && !profileCoveringDetail) {
                        val profile = userProfileState.profile
                        val isSelf = profile != null &&
                            profile.userName.isNotBlank() &&
                            profile.userName.equals(authState.userName, ignoreCase = true)
                        UserProfileScreen(
                            state = userProfileState,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onSectionSelected = { userProfileViewModel.loadSection(it) },
                            onOpenArticle = openArticle,
                            onOpenUser = openUser,
                            onRetry = { userProfileViewModel.loadSection(userProfileState.section, force = true) },
                            onLoadMore = { userProfileViewModel.loadMore() },
                            reserveSocialActions = authState.isLoggedIn && profile != null && !isSelf,
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    if (shellState.viewingMine != null) {
                        MyContentScreen(
                            state = myContentState,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onOpenArticle = openArticle,
                            onOpenUser = openUser,
                            onRetry = { myContentViewModel.open(myContentState.section ?: return@MyContentScreen, force = true) },
                            onLoadMore = { myContentViewModel.loadMore() },
                            onOpenDraft = { draft ->
                                // 拉草稿详情 → 装进发帖页 → 打开继续编辑 / 保存草稿。
                                appScope.launch {
                                    runCatching {
                                        container.myContentRepository.loadDraftDetail(draft.id)
                                    }.onSuccess { detail ->
                                        composerViewModel.startDraft(detail)
                                        shellViewModel.setComposerVisible(true)
                                    }.onFailure { err ->
                                        copiedHint = err.message?.takeIf { it.isNotBlank() } ?: "读取草稿失败"
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // 「我的动态」分区页：每个入口一个整页列表，自己开在「我的」页之上。
                    shellState.viewingMySection?.let { section ->
                        MyDynamicsScreen(
                            state = profileState,
                            section = section,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onOpenArticle = openArticle,
                            onOpenUser = openUser,
                            onRetry = { profileViewModel.loadMySection(section, force = true) },
                            onLoadMore = { profileViewModel.loadMoreMySection() },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // 设置页：从「我的」右上角齿轮进来，整页子页。
                    if (shellState.settingsVisible) {
                        SettingsScreen(
                            // 顶距只略收一点：主壳 top 含淡出区，设置页略贴顶但不顶到玻璃里。
                            contentPadding = PaddingValues(
                                top = (top - 8.dp).coerceAtLeast(insets.statusBar + TopBarBandHeight + 8.dp),
                                bottom = bottom,
                            ),
                            themeMode = shellState.themeMode,
                            onThemeModeSelected = { shellViewModel.setThemeMode(it) },
                            renderQuality = shellState.renderQuality,
                            onRenderQualitySelected = { shellViewModel.setRenderQuality(it) },
                            onLogout = {
                                shellViewModel.closeSettings()
                                conversationViewModel.closeConversation()
                                shellViewModel.selectTab(AppTab.Articles)
                                authViewModel.logout()
                                loginRequested = true
                            },
                            onOpenAbout = { aboutVisible = true },
                            accounts = authState.accounts,
                            onSwitchAccount = { userName ->
                                if (authViewModel.switchAccount(userName)) {
                                    shellViewModel.closeSettings()
                                    conversationViewModel.closeConversation()
                                    shellViewModel.selectTab(AppTab.Chat)
                                }
                            },
                            onAddAccount = {
                                shellViewModel.closeSettings()
                                conversationViewModel.closeConversation()
                                shellViewModel.selectTab(AppTab.Articles)
                                authViewModel.beginAddAccount()
                                loginRequested = true
                            },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // ── P0-11 关于页：盖在设置页之上 ──
                    if (aboutVisible) {
                        val aboutContext = LocalContext.current
                        AboutScreen(
                            versionName = BuildConfig.VERSION_NAME,
                            checking = updateState.checking,
                            upToDate = updateState.upToDate,
                            onCheckUpdate = { updateViewModel.checkManually(BuildConfig.VERSION_NAME) },
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onOpenUrl = { url ->
                                runCatching {
                                    aboutContext.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            Uri.parse(url),
                                        ),
                                    )
                                }
                            },
                            onOpenFeedbackDm = { userName ->
                                if (authState.token.isNullOrBlank()) {
                                    copiedHint = "请先登录后再私信反馈"
                                } else {
                                    aboutVisible = false
                                    shellViewModel.closeSettings()
                                    shellViewModel.selectTab(AppTab.Messages)
                                    conversationViewModel.openByUserName(userName = userName)
                                }
                            },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // 文章详情是全局叠层：盖在主壳 / 个人页 / 我的内容之上。
                    // 进详情不切 tab，所以从「我的」页进详情，返回就回到「我的」页；
                    // 文章列表始终留在组合里（Pager 不销毁），滚动位置自然保留。
                    if (detailOpen) {
                        ArticleDetailScreen(
                            state = articleState,
                            commentState = commentState,
                            interactionState = interactionState,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onBack = { articleViewModel.closeDetail() },
                            onRetry = { articleState.selectedArticleId?.let { openArticle(it) } },
                            onOpenUser = openUser,
                            onLoadMoreComments = { commentViewModel.loadMore() },
                            onOpenCommentInput = {
                                commentViewModel.clearError()
                                commentViewModel.setReplyTo(null)
                                commentsAutoFocus = true
                                commentsOverlayVisible = true
                            },
                            onReplyTo = { comment ->
                                commentViewModel.clearError()
                                commentViewModel.setReplyTo(comment)
                                commentsAutoFocus = true
                                commentsOverlayVisible = true
                            },
                            onDeleteComment = { comment -> commentViewModel.deleteComment(comment.id) },
                            onThankComment = { commentViewModel.thankComment(it) },
                            onVoteComment = { commentViewModel.toggleVote(it) },
                            onCommentReaction = { comment, _ -> commentReactionTarget = comment },
                            onOpenReactionPicker = {
                                interactionViewModel.loadEmojiOptions()
                                reactionPickerVisible = true
                            },
                            onRewardRequest = { rewardArticleConfirmVisible = true },
                            commentsJumpTick = commentsJumpTick,
                            onCapsuleVisible = { detailCapsuleVisible = it },
                            onStatusBarHiddenChange = { detailStatusBarHidden = it },
                            onOpenLink = { handleContentLink(it) },
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                    // 详情内点头像：个人页盖在详情之上（返回先关个人页，文章还在）。
                    if (shellState.viewingUser != null && profileCoveringDetail) {
                        val profile = userProfileState.profile
                        val isSelf = profile != null &&
                            profile.userName.isNotBlank() &&
                            profile.userName.equals(authState.userName, ignoreCase = true)
                        UserProfileScreen(
                            state = userProfileState,
                            contentPadding = PaddingValues(top = top, bottom = bottom),
                            onSectionSelected = { userProfileViewModel.loadSection(it) },
                            onOpenArticle = openArticle,
                            onOpenUser = openUser,
                            onRetry = { userProfileViewModel.loadSection(userProfileState.section, force = true) },
                            onLoadMore = { userProfileViewModel.loadMore() },
                            reserveSocialActions = authState.isLoggedIn && profile != null && !isSelf,
                            modifier = Modifier.fillMaxSize().background(fishPiBackdropColor()),
                        )
                    }
                }
            },
            overlayContent = { backdrop ->
                ShellGlassOverlay(
                    shellState = shellState,
                    articleState = articleState,
                    chatState = chatState,
                    profileState = profileState,
                    notificationState = notificationState,
                    conversationState = conversationState,
                    userProfileState = userProfileState,
                    myContentState = myContentState,
                    detailOpen = detailOpen,
                    detailChrome = effectiveDetailChrome,
                    profileCoveringDetail = profileCoveringDetail,
                    onProfileAboveDetailChange = { profileAboveDetail = it },
                    tabsVisible = tabsVisible,
                    searchVisible = searchVisible,
                    insets = insets,
                    backdrop = backdrop,
                    articleViewModel = articleViewModel,
                    chatViewModel = chatViewModel,
                    notificationViewModel = notificationViewModel,
                    profileViewModel = profileViewModel,
                    shellViewModel = shellViewModel,
                    userProfileViewModel = userProfileViewModel,
                    myContentViewModel = myContentViewModel,
                    chatHistoryMode = chatHistoryMode,
                    chatUnseenCount = chatUnseenCount,
                    onChatScrollToBottom = { chatScrollToBottom++ },
                    onTabReselect = { tab ->
                        when (tab) {
                            AppTab.Chat -> chatScrollToBottom++
                            AppTab.Articles -> {
                                articleScrollToTop++
                                articleViewModel.loadArticles(force = true)
                            }
                            else -> Unit
                        }
                    },
                    onChatActions = { togglePanel(ComposerPanel.Actions) },
                    onOpenEmoji = { togglePanel(ComposerPanel.Emoji) },
                    composerPanel = composerPanel,
                    panelHeight = panelHeight,
                    onTogglePanel = togglePanel,
                    emojiViewModel = emojiViewModel,
                    emojiState = emojiState,
                    onEditTopic = {
                        chatViewModel.clearTopicError()
                        topicEditVisible = true
                    },
                    onManagePhrases = {
                        togglePanel(ComposerPanel.None)
                        phraseManagerVisible = true
                    },
                    onShowRedPacketComposer = { chatViewModel.showRedPacketComposer(true) },
                    onFlashMessage = { copiedHint = it },
                    interactionViewModel = interactionViewModel,
                    interactionState = interactionState,
                    onCommentJump = {
                        // 看评论 = 单独弹出评论列表，不把正文滚走。
                        commentViewModel.clearError()
                        commentsAutoFocus = false
                        commentsOverlayVisible = true
                    },
                    onCommentCompose = {
                        commentViewModel.clearError()
                        commentViewModel.setReplyTo(null)
                        commentsAutoFocus = true
                        commentsOverlayVisible = true
                    },
                    onOpenReactionPicker = {
                        interactionViewModel.loadEmojiOptions()
                        reactionPickerVisible = true
                    },
                    onThankArticleRequest = { thankArticleConfirmVisible = true },
                    aboutVisible = aboutVisible,
                    onCloseAbout = { aboutVisible = false },
                    composerEditing = composerState.editingArticleId != null,
                    composerFullscreen = composerFullscreen,
                    onComposerExitFullscreen = { composerFullscreen = false },
                    composerSubmitting = composerState.submitting,
                    onComposerDismiss = { shellViewModel.setComposerVisible(false) },
                    onComposerSubmit = { composerViewModel.submit() },
                    onComposerSaveDraft = {
                        if (composerViewModel.saveDraftNow()) {
                            copiedHint = "草稿已保存"
                        }
                    },
                    conversationViewModel = conversationViewModel,
                    breezemoonViewModel = breezemoonViewModel,
                    breezemoonState = breezemoonState,
                    onComposeArticle = { shellViewModel.setComposerVisible(true) },
                    followViewModel = followViewModel,
                    followState = followState,
                    authUserName = authState.userName,
                    isLoggedIn = !authState.token.isNullOrBlank(),
                    detailCapsuleVisible = detailCapsuleVisible,
                    // 底部占位按输入面板 / 导航胶囊的实测高度算：
                    // 用了实测值，键盘收起和弹起时「最新消息↔面板」的间距才是同一个数。
                    onComposerMeasured = { composerHeightPx = it },
                    onPanelMeasured = { panelHeightPx = it },
                    onNavBarMeasured = { navBarHeightPx = maxOf(navBarHeightPx, it) },
                )

                // 应用内提示：必须放在 overlayContent 里，玻璃控件进采样层会递归采到自己。
                InAppAlertBanner(
                    alert = alertState,
                    topOffset = alertTop,
                    backdrop = backdrop,
                    onClick = { alert ->
                        alertViewModel.dismiss(alert.id)
                        alert.target?.let(shellViewModel::selectTab)
                        alert.peerId?.let { peerId ->
                            conversationViewModel.openIncoming(peerId, alert.peerName)
                        }
                    },
                    onDismiss = alertViewModel::dismiss,
                )

                if (shellState.onlineSheetVisible) {
                    OnlineUsersSheet(
                        users = chatState.onlineUsers,
                        total = chatState.onlineTotal,
                        sampledAt = chatState.onlineSampledAt,
                        complete = chatState.onlineComplete,
                        connection = chatState.connection,
                        onRefresh = { chatViewModel.refreshAll(notify = true) },
                        onDismiss = { shellViewModel.setOnlineSheetVisible(false) },
                        onOpenUser = openUser,
                    )
                }

                if (topicEditVisible) {
                    TopicEditSheet(
                        current = chatState.topic,
                        saving = chatState.topicSaving,
                        error = chatState.topicError,
                        onSubmit = { text -> chatViewModel.updateTopic(text) },
                        onDismiss = {
                            chatViewModel.clearTopicError()
                            topicEditVisible = false
                        },
                    )
                }

                if (phraseManagerVisible) {
                    ChatPhraseManagerSheet(
                        phrases = chatState.phrases,
                        onAdd = { chatViewModel.addPhrase(it) },
                        onRemove = { chatViewModel.removePhrase(it) },
                        onDismiss = { phraseManagerVisible = false },
                    )
                }

                // ── 长按消息：贴气泡横条（不是底部 sheet）──
                messageActionTarget?.let { target ->
                    val msg = target.message
                    MessageActionBubble(
                        target = target,
                        isMine = msg.authorUserName == authState.userName ||
                            msg.authorId == profileState.profile?.id,
                        revoking = chatState.revokingMessageId == msg.id,
                        onDismiss = { messageActionTarget = null },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(msg.content))
                            copiedHint = "已复制"
                        },
                        onQuote = { chatViewModel.quoteMessage(msg) },
                        onAtUser = { chatViewModel.atUser(msg.authorUserName) },
                        onRepeat = { chatViewModel.repeatMessage(msg) },
                        onRevoke = {
                            messageActionTarget = null
                            revokeConfirmTarget = msg
                        },
                        onReact = {
                            chatReactionTarget = msg
                            interactionViewModel.loadEmojiOptions()
                            reactionPickerVisible = true
                        },
                        onAddEmoji = { url ->
                            // 先给即时反馈：网络返回前用户也能看到提示（以前只在结束后闪一下，容易错过）。
                            copiedHint = "正在加入表情包…"
                            // 用外层 scope：菜单 dismiss 后 let 块会离开组合，局部 scope 会被取消。
                            appScope.launch {
                                copiedHint = runCatching {
                                    emojiViewModel.addEmojiFromUrl(url)
                                }.getOrElse { err ->
                                    err.message?.takeIf { it.isNotBlank() } ?: "加入表情包失败"
                                }
                            }
                        },
                    )
                }
                revokeConfirmTarget?.let { target ->
                    GlasmioBottomSheet(
                        onDismissRequest = { revokeConfirmTarget = null },
                        title = "撤回消息",
                        visible = true,
                        fitContent = true,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = "确定要撤回这条消息吗？撤回后双方都看不到它。",
                                fontSize = 13.sp,
                                color = GlasmioTheme.colors.secondaryContent,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "取消",
                                    fontSize = 14.sp,
                                    color = GlasmioTheme.colors.secondaryContent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(GlasmioTheme.colors.systemGray5)
                                        .clickable { revokeConfirmTarget = null }
                                        .padding(horizontal = 18.dp, vertical = 9.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                PlainPillButton(
                                    text = "撤回",
                                    onClick = {
                                        revokeConfirmTarget = null
                                        chatViewModel.revokeMessage(target.id)
                                    },
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                // ── P0-3 红包：发送与详情 ──
                if (chatState.redPacketComposerVisible) {
                    RedPacketComposerSheet(
                        onlineUsers = chatState.onlineUsers,
                        sending = chatState.sending,
                        error = chatState.error,
                        onDismiss = { chatViewModel.showRedPacketComposer(false) },
                        onSend = { type, money, count, message, recipients, gesture ->
                            chatViewModel.sendRedPacket(type, money, count, message, recipients, gesture)
                        },
                    )
                }
                if (chatState.redPacketDetail != null || chatState.redPacketLoading) {
                    val detail = chatState.redPacketDetail
                    if (detail != null) {
                        RedPacketDetailSheet(
                            detail = detail,
                            loading = false,
                            claiming = chatState.redPacketClaiming,
                            claimedAmount = chatState.redPacketClaimedAmount,
                            myUserName = authState.userName,
                            onClaim = { gesture -> chatViewModel.claimRedPacket(detail.id, gesture) },
                            onDismiss = { chatViewModel.closeRedPacketDetail() },
                        )
                    }
                }

                // ── 独立评论弹层：看完关掉继续读正文；底部输入栏直接发评论 ──
                if (commentsOverlayVisible && detailOpen) {
                    ArticleCommentsSheet(
                        commentState = commentState,
                        articleAuthorUserName = articleState.detail?.summary?.authorUserName.orEmpty(),
                        emojiState = emojiState,
                        onDismiss = {
                            commentsOverlayVisible = false
                            commentsAutoFocus = false
                            commentViewModel.setReplyTo(null)
                            commentViewModel.clearError()
                        },
                        onLoadMore = { commentViewModel.loadMore() },
                        onRetry = { articleState.selectedArticleId?.let { commentViewModel.open(it, force = true) } },
                        onOpenUser = openUser,
                        onReplyTo = { comment -> commentViewModel.setReplyTo(comment) },
                        onDelete = { comment -> commentViewModel.deleteComment(comment.id) },
                        onThank = { commentViewModel.thankComment(it) },
                        onVote = { commentViewModel.toggleVote(it) },
                        onReaction = { comment, _ -> commentReactionTarget = comment },
                        onCancelReply = { commentViewModel.setReplyTo(null) },
                        onAnonymousChange = { commentViewModel.setAnonymous(it) },
                        onUploadImage = { uri -> commentViewModel.uploadCommentImage(uri) },
                        onEnsureEmoji = { emojiViewModel.load() },
                        onLoadEmojiGroup = { emojiViewModel.loadGroup(it) },
                        onRetryEmoji = { emojiViewModel.load(force = true) },
                        onAddEmojiFromUri = { uri -> emojiViewModel.addEmojiFromUri(uri) },
                        onDeleteEmoji = { item -> emojiViewModel.removeEmoji(item) },
                        onEmojiFlash = { copiedHint = it },
                        onSubmitComment = { text -> commentViewModel.postComment(text) },
                        autoFocusInput = commentsAutoFocus,
                        onOpenLink = { handleContentLink(it) },
                    )
                }

                // ── P0-5 表态选择：聊天消息 / 评论 / 文章 ──
                if (reactionPickerVisible) {
                    ReactionPickerSheet(
                        options = if (interactionState.emojisLoaded && interactionState.emojiOptions.isNotEmpty()) {
                            interactionState.emojiOptions
                        } else {
                            FallbackReactionEmojis
                        },
                        onPick = { item ->
                            val chatTarget = chatReactionTarget
                            val commentTarget = commentReactionTarget
                            when {
                                chatTarget != null ->
                                    chatViewModel.toggleMessageReaction(chatTarget.id, item.value)
                                commentTarget != null ->
                                    commentViewModel.toggleReaction(commentTarget, item.value)
                                else -> interactionViewModel.toggleReaction(item.value)
                            }
                            reactionPickerVisible = false
                            chatReactionTarget = null
                            commentReactionTarget = null
                        },
                        onDismiss = {
                            reactionPickerVisible = false
                            chatReactionTarget = null
                            commentReactionTarget = null
                        },
                    )
                }

                // ── 二次确认：用 Glasmio 中间弹窗，不再用底部 sheet ──
                if (thankArticleConfirmVisible) {
                    GlasmioAlertDialog(
                        onDismissRequest = { thankArticleConfirmVisible = false },
                        title = "感谢文章",
                        message = "感谢作者会从你的积分里扣 15 分送给对方，且不能撤销。确定要感谢吗？",
                        visible = true,
                        buttonLayout = GlasmioAlertButtonLayout.SideBySide,
                        buttons = listOf(
                            GlasmioAlertButtonSpec(
                                "取消",
                                { thankArticleConfirmVisible = false },
                                role = GlasmioAlertButtonRole.Cancel,
                            ),
                            GlasmioAlertButtonSpec(
                                "感谢 TA",
                                {
                                    thankArticleConfirmVisible = false
                                    interactionViewModel.thank()
                                },
                            ),
                        ),
                    )
                }

                pendingExternalUrl?.let { pendingUrl ->
                    val browserContext = LocalContext.current
                    GlasmioAlertDialog(
                        onDismissRequest = { pendingExternalUrl = null },
                        title = "打开外部网站",
                        message = "即将离开摸鱼派打开外部网站，请注意链接安全。\n\n$pendingUrl",
                        visible = true,
                        buttonLayout = GlasmioAlertButtonLayout.SideBySide,
                        buttons = listOf(
                            GlasmioAlertButtonSpec(
                                "取消",
                                { pendingExternalUrl = null },
                                role = GlasmioAlertButtonRole.Cancel,
                            ),
                            GlasmioAlertButtonSpec(
                                "仍然打开",
                                {
                                    pendingExternalUrl = null
                                    runCatching {
                                        browserContext.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                Uri.parse(pendingUrl),
                                            ),
                                        )
                                    }
                                },
                            ),
                        ),
                    )
                }

                if (rewardArticleConfirmVisible) {
                    val rewardPoint = articleState.detail?.rewardPoint ?: 0
                    GlasmioAlertDialog(
                        onDismissRequest = { rewardArticleConfirmVisible = false },
                        title = "打赏可见",
                        message = if (rewardPoint > 0) {
                            "打赏 ${rewardPoint} 积分后可查看隐藏内容，确定继续吗？"
                        } else {
                            "打赏后可查看隐藏内容，确定继续吗？"
                        },
                        visible = true,
                        buttonLayout = GlasmioAlertButtonLayout.SideBySide,
                        buttons = listOf(
                            GlasmioAlertButtonSpec(
                                "取消",
                                { rewardArticleConfirmVisible = false },
                                role = GlasmioAlertButtonRole.Cancel,
                            ),
                            GlasmioAlertButtonSpec(
                                "确认打赏",
                                {
                                    rewardArticleConfirmVisible = false
                                    articleViewModel.rewardArticle()
                                },
                            ),
                        ),
                    )
                }

                // ── 版本提示：点下载后收起卡片；进度/完成走状态栏，点通知安装 ──
                updateState.update?.let { info ->
                    if (updateState.promptVisible) {
                        UpdateAvailableCard(
                            versionLabel = info.versionName.removePrefix("v"),
                            releaseNotes = info.releaseNotes,
                            backdrop = backdrop,
                            downloading = updateState.downloading,
                            downloadProgress = updateState.downloadProgress,
                            downloadFailed = updateState.downloadFailed,
                            needInstallPermission = updateState.needInstallPermission,
                            statusHint = updateState.error,
                            onDownload = {
                                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.POST_NOTIFICATIONS,
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    updateViewModel.downloadUpdate()
                                } else {
                                    updateNotificationPermissionLauncher.launch(
                                        android.Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                }
                            },
                            onOpenGithub = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            Uri.parse(info.htmlUrl),
                                        ),
                                    )
                                }
                            },
                            onOpenInstallPermission = {
                                updateViewModel.openInstallPermissionSettings()
                            },
                            onRetryInstall = { updateViewModel.installDownloaded() },
                            onDismiss = { updateViewModel.dismiss() },
                        )
                    }
                }

                // 轻提示：复制成功 / 加入表情包 / 更新已转后台下载。
                // 偏上一点，避免被聊天输入栏 / 面板挡住中心。
                val toastText = copiedHint ?: updateState.snackMessage
                toastText?.let { hint ->
                    val holdMs = when {
                        hint.startsWith("正在") -> 12_000L // 等结果覆盖；结果到了会换文案重进此块
                        else -> 2200L
                    }
                    LaunchedEffect(hint) {
                        kotlinx.coroutines.delay(holdMs)
                        if (copiedHint == hint) copiedHint = null
                        if (updateState.snackMessage == hint) updateViewModel.consumeSnackMessage()
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = TopBarBandHeight + 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlasmioTheme.colors.elevatedBackground)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(text = hint, fontSize = 13.sp, color = GlasmioTheme.colors.content)
                    }
                }
            },
        )
    }
}

/**
 * 采样层里的页面内容。
 *
 * 四个 tab 用 [HorizontalPager] 承载，但 **手势滑动是关掉的**（`userScrollEnabled = false`）：
 * 大 tab 只能靠底部导航栏切换，避免在聊天列表里横滑误触。分类页（文章 4 类 / 通知 5 类）
 * 各自的 pager 仍然可以左右滑。
 *
 * 每个页面自己滚，顶栏 / 底栏 / 输入栏用 contentPadding 让位，内容会滑到玻璃底下被模糊。
 */
@Composable
private fun ShellContent(
    authState: AuthUiState,
    articleState: ArticleUiState,
    chatState: ChatUiState,
    profileState: ProfileUiState,
    notificationState: NotificationUiState,
    conversationState: ConversationUiState,
    breezemoonState: BreezemoonUiState,
    shellState: ShellUiState,
    contentPadding: PaddingValues,
    listContentPadding: PaddingValues = contentPadding,
    imeInset: Dp,
    topBarInset: Dp,
    onShowLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenArticle: (String) -> Unit,
    onOpenLink: (String) -> Unit = {},
    onOpenMine: (MineSection) -> Unit,
    articleViewModel: ArticleViewModel,
    chatViewModel: ChatViewModel,
    profileViewModel: ProfileViewModel,
    notificationViewModel: NotificationViewModel,
    shellViewModel: ShellViewModel,
    conversationViewModel: ConversationViewModel,
    breezemoonViewModel: BreezemoonViewModel,
    emojiViewModel: EmojiViewModel,
    emojiState: EmojiUiState,
    onChatHistoryModeChange: (Boolean) -> Unit = {},
    onChatUnseenChange: (Int) -> Unit,
    chatScrollToBottomToken: Int,
    /** 再点「文章」Tab：当前分类列表滚回顶部。 */
    articleScrollToTopToken: Int = 0,
    /** 长按消息 → 主壳弹出贴气泡操作横条。 */
    onLongPressMessage: (MessageMenuTarget) -> Unit = {},
    /** 长按头像 → 输入框插入 @登录名。 */
    onAtUser: (String) -> Unit = {},
    /** 点红包卡片 → 打开红包详情（P0-3）。 */
    onOpenRedPacket: (ChatMessage) -> Unit = {},
    /** 文章页右下角浮动「发帖」按钮 → 打开发帖页（P0-6）。 */
    onComposeArticle: () -> Unit = {},
) {
    // 分页里保留「通知」这一页（从「我的」进，底部导航高亮回落）；清风明月是整页叠层，不在分页里。
    val tabs = remember {
        listOf(AppTab.Chat, AppTab.Articles, AppTab.Messages, AppTab.Profile, AppTab.Notifications)
    }
    val pagerState = rememberPagerState(
        initialPage = tabs.indexOf(shellState.tab).coerceAtLeast(0),
        pageCount = { tabs.size },
    )
    // 点底部导航栏 → 动画滚到那一页；停稳 → 同步当前 tab。
    LaunchedEffect(shellState.tab) {
        val target = tabs.indexOf(shellState.tab)
        // 瞬时切页：动画滑动会让私信等页从中间「闪」一下，内容还在排版。
        if (target >= 0 && pagerState.currentPage != target) pagerState.scrollToPage(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            shellViewModel.selectTab(tabs[page])
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        // 大 tab 之间不允许手势滑动，只认底部导航栏。
        userScrollEnabled = false,
        // 保留左右各一页：切 tab 时目标页已经组合完成，不需要在动画首帧
        // 同步跑完「整页重建 + 测量 + 布局」，这是切 tab 掉帧的主因。
        beyondViewportPageCount = 1,
    ) { page ->
        when (tabs[page]) {
            AppTab.Chat -> ChatScreen(
                state = chatState,
                currentUserName = authState.userName,
                isLoggedIn = authState.isLoggedIn,
                contentPadding = contentPadding,
                topBarInset = topBarInset,
                imeInset = imeInset,
                onRequireLogin = onShowLogin,
                onRetry = { chatViewModel.refreshAll() },
                onLoadOlder = { chatViewModel.loadOlder() },
                onOpenUser = onOpenUser,
                onOpenLink = onOpenLink,
                onLongPressMessage = onLongPressMessage,
                onAtUser = onAtUser,
                onOpenRedPacket = onOpenRedPacket,
                onHistoryModeChange = onChatHistoryModeChange,
                onUnseenCountChange = onChatUnseenChange,
                scrollToBottomToken = chatScrollToBottomToken,
                onDismissConnectionHint = { chatViewModel.dismissConnectionHint() },
                // 相邻页会被保留，隐藏时必须关掉聊天室里的无限动画（唱片旋转），
                // 否则它一直在请求窗口重绘，别的 tab 也跟着掉帧。
                isActive = shellState.tab == AppTab.Chat,
                modifier = Modifier.fillMaxSize(),
            )
            AppTab.Articles -> ArticleScreen(
                state = articleState,
                contentPadding = contentPadding,
                topBarInset = topBarInset,
                onTypeSelected = { type -> articleViewModel.loadArticles(type) },
                onArticleClick = onOpenArticle,
                onRetry = { type -> articleViewModel.loadArticles(type, force = true) },
                onOpenUser = onOpenUser,
                onLoadMore = { type -> articleViewModel.loadMore(type) },
                scrollToTopToken = articleScrollToTopToken,
                modifier = Modifier.fillMaxSize(),
            )
            AppTab.Notifications -> NotificationsScreen(
                state = notificationState,
                contentPadding = contentPadding,
                onCategorySelected = { category -> notificationViewModel.load(category) },
                onItemClick = { item ->
                    val articleId = item.articleId.ifBlank {
                        (FishPiLinks.resolve(item.url) as? FishPiLinkTarget.Article)
                            ?.articleId
                            .orEmpty()
                    }
                    when {
                        articleId.isNotBlank() -> onOpenArticle(articleId)
                        item.category == "following" && item.actorUserName.isNotBlank() -> {
                            onOpenUser(item.actorUserName)
                        }
                        item.url.isNotBlank() -> onOpenLink(item.url)
                    }
                },
                onMarkRead = { item -> notificationViewModel.markRead(item) },
                onRetry = { category -> notificationViewModel.load(category, force = true) },
                onLogin = onShowLogin,
                onLoadMore = { category -> notificationViewModel.loadMore(category) },
                onMarkAllRead = { notificationViewModel.markAllRead() },
                onOpenLink = onOpenLink,
                modifier = Modifier.fillMaxSize(),
            )
            AppTab.Messages -> {
                val context = LocalContext.current
                var pmPhotoUri by remember { mutableStateOf<Uri?>(null) }
                val pmImagePicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickMultipleVisualMedia(9),
                ) { uris ->
                    if (uris.isNotEmpty()) conversationViewModel.sendImages(uris)
                }
                val pmCameraLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.TakePicture(),
                ) { saved ->
                    if (saved) pmPhotoUri?.let { conversationViewModel.sendImages(listOf(it)) }
                    pmPhotoUri = null
                }
                DirectMessageScreen(
                    state = conversationState,
                    isLoggedIn = authState.isLoggedIn,
                    onlineUserNames = chatState.onlineUsers.map { it.userName }.filter { it.isNotBlank() }.toSet(),
                    contentPadding = contentPadding,
                    listContentPadding = listContentPadding,
                    onLogin = onShowLogin,
                    onRefresh = { conversationViewModel.refreshConversations(notify = true) },
                    onOpenConversation = { conversationViewModel.openConversation(it) },
                    onCloseConversation = { conversationViewModel.closeConversation() },
                    onSend = { conversationViewModel.send(it) },
                    onRetrySend = { conversationViewModel.retrySend() },
                    onTransferVisible = { conversationViewModel.setTransferVisible(it) },
                    onTransfer = { userName, amount, memo ->
                        conversationViewModel.transfer(userName, amount, memo)
                    },
                    onOpenUser = onOpenUser,
                    onOpenLink = onOpenLink,
                    onPickImages = {
                        pmImagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onTakePhoto = {
                        val uri = newPhotoUri(context)
                        pmPhotoUri = uri
                        if (uri != null) pmCameraLauncher.launch(uri)
                    },
                    emojiContent = { onPick ->
                        LaunchedEffect(Unit) { emojiViewModel.load() }
                        EmojiPickerBody(
                            state = emojiState,
                            onPickText = onPick,
                            // 私人图片表情直接发出去，别往输入框塞 Markdown 源码。
                            onPickImage = { name, url ->
                                conversationViewModel.send("![$name]($url)")
                            },
                            onLoadGroup = { emojiViewModel.loadGroup(it) },
                            onRetry = { emojiViewModel.load(force = true) },
                            onAddFromUri = { uri -> emojiViewModel.addEmojiFromUri(uri) },
                            onDelete = { item -> emojiViewModel.removeEmoji(item) },
                            onFlash = { msg ->
                                android.widget.Toast
                                    .makeText(context, msg, android.widget.Toast.LENGTH_SHORT)
                                    .show()
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AppTab.Profile -> ProfileScreen(
                state = profileState,
                contentPadding = contentPadding,
                onLogin = onShowLogin,
                onRefresh = { profileViewModel.load(notify = true) },
                onOpenMine = onOpenMine,
                onOpenMySection = { section -> shellViewModel.openMySection(section) },
                onClaimReward = { profileViewModel.claimYesterdayReward() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 玻璃层：顶栏玻璃带（含状态栏） + 固定分类栏 + 聊天输入栏 + 底部导航栏。
 *
 * 顶栏是一条**整条玻璃带**（不是两个悬空圆钮——悬空钮中间会漏出内容，看着像渲染坏了），
 * 用渐进模糊：栏内满强度，向页面方向淡出。玻璃带从屏幕顶端开始，状态栏也在模糊范围内。
 */
@Composable
private fun ShellGlassOverlay(
    shellState: ShellUiState,
    articleState: ArticleUiState,
    chatState: ChatUiState,
    profileState: ProfileUiState,
    notificationState: NotificationUiState,
    conversationState: ConversationUiState,
    userProfileState: UserProfileUiState,
    myContentState: MyContentUiState,
    detailOpen: Boolean,
    /** 顶栏/底栏立刻切到详情态（含 opening），避免右上角按钮先右闪再消失。 */
    detailChrome: Boolean = detailOpen,
    /** 详情内打开的个人页盖在上面时，关掉详情胶囊等。 */
    profileCoveringDetail: Boolean = false,
    onProfileAboveDetailChange: (Boolean) -> Unit = {},
    tabsVisible: Boolean,
    searchVisible: Boolean,
    insets: ShellInsets,
    backdrop: io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop,
    articleViewModel: ArticleViewModel,
    chatViewModel: ChatViewModel,
    notificationViewModel: NotificationViewModel,
    profileViewModel: ProfileViewModel,
    shellViewModel: ShellViewModel,
    userProfileViewModel: UserProfileViewModel,
    myContentViewModel: MyContentViewModel,
    emojiViewModel: EmojiViewModel,
    emojiState: EmojiUiState,
    chatHistoryMode: Boolean,
    chatUnseenCount: Int,
    onChatScrollToBottom: () -> Unit,
    /** 再点当前底部 Tab（Glasmio onReselect）。 */
    onTabReselect: (AppTab) -> Unit = {},
    onChatActions: () -> Unit,
    onOpenEmoji: () -> Unit,
    /** 输入栏下方那块内嵌面板当前显示什么。 */
    composerPanel: ComposerPanel,
    /** 面板高度（对齐键盘）。 */
    panelHeight: Dp,
    /** 切换 / 收起面板；由外层统一管理，因为它同时要收起键盘、改列表底部留白。 */
    onTogglePanel: (ComposerPanel) -> Unit,
    /** 打开「修改话题」弹窗（那是真正的输入弹窗，仍走 BottomSheet）。 */
    onEditTopic: () -> Unit,
    /** 打开候选词管理（输入口令联想）。 */
    onManagePhrases: () -> Unit = {},
    /** 打开发红包 sheet（P0-3）。 */
    onShowRedPacketComposer: () -> Unit = {},
    /** 轻提示（加入/删除表情包等）。 */
    onFlashMessage: (String) -> Unit = {},
    /** 详情悬浮胶囊：互动 ViewModel 与状态（点赞态、表态）。 */
    interactionViewModel: InteractionViewModel,
    interactionState: InteractionUiState,
    /** 胶囊「评论」：只滚到评论区。 */
    onCommentJump: () -> Unit = {},
    /** 胶囊「写评论」：打开评论输入框。 */
    onCommentCompose: () -> Unit = {},
    /** 胶囊「表态」：加载表情目录并打开选择弹层。 */
    onOpenReactionPicker: () -> Unit = {},
    /** 胶囊「感谢」：弹二次确认。 */
    onThankArticleRequest: () -> Unit = {},
    /** P0-11 关于页可见（盖在设置页上，顶栏返回栏归它）。 */
    aboutVisible: Boolean = false,
    /** 关闭关于页（aboutVisible 是外层局部状态，这里只能通过回调关）。 */
    onCloseAbout: () -> Unit = {},
    /** P0-6 发帖页是否处于编辑模式（决定顶栏标题）。 */
    composerEditing: Boolean = false,
    composerFullscreen: Boolean = false,
    onComposerExitFullscreen: () -> Unit = {},
    /** 发帖页底部玻璃胶囊：取消 / 发布（键盘弹起时外壳会藏掉，避免顶飞）。 */
    composerSubmitting: Boolean = false,
    onComposerDismiss: () -> Unit = {},
    onComposerSubmit: () -> Unit = {},
    onComposerSaveDraft: () -> Unit = {},
    conversationViewModel: ConversationViewModel? = null,
    breezemoonViewModel: BreezemoonViewModel? = null,
    breezemoonState: BreezemoonUiState = BreezemoonUiState(),
    onComposeArticle: () -> Unit = {},
    followViewModel: FollowViewModel? = null,
    followState: FollowUiState = FollowUiState(),
    authUserName: String = "",
    isLoggedIn: Boolean = false,
    detailCapsuleVisible: Boolean = true,
    onComposerMeasured: (Int) -> Unit,
    /** 面板的实测高度：功能菜单按内容自适应，列表底部留白要按它算。 */
    onPanelMeasured: (Int) -> Unit,
    onNavBarMeasured: (Int) -> Unit,
) {
    val tabs = remember {
        listOf(
            GlasmioTabItem(AppTab.Chat, "聊天室", SfSymbol.RadioWaves),
            GlasmioTabItem(AppTab.Articles, "文章", SfSymbol.SquareStack),
            GlasmioTabItem(AppTab.Messages, "私信", SfSymbol.Paperplane),
            GlasmioTabItem(AppTab.Profile, "我的", SfSymbol.PersonFilled),
        )
    }
    // 第一版不做滚动折叠，导航栏常驻展开态。
    val compactProgress = remember { mutableStateOf(0f) }

    // 相册：系统照片选择器，不用任何存储权限。
    // 拍照：系统相机 + FileProvider 临时文件，同样不需要 CAMERA 权限（相机是另一个应用）。
    val context = LocalContext.current
    var shareArticleVisible by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    LaunchedEffect(detailOpen) {
        if (!detailOpen) shareArticleVisible = false
    }
    // 面板展开时返回键先收面板：它是聊天页里最上一层的东西，比切 tab 优先。
    BackHandler(enabled = composerPanel != ComposerPanel.None) {
        onTogglePanel(ComposerPanel.None)
    }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MaxChatImages),
    ) { uris ->
        if (uris.isNotEmpty()) chatViewModel.addImages(uris)
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { saved ->
        if (saved) photoUri?.let { chatViewModel.addImages(listOf(it)) }
        photoUri = null
    }
    val viewingUser = shellState.viewingUser
    val viewingMine = shellState.viewingMine
    val viewingMySection = shellState.viewingMySection
    val notificationsOpen = shellState.tab == AppTab.Notifications
    val subPageOpen = viewingUser != null || viewingMine != null ||
        viewingMySection != null || shellState.settingsVisible ||
        shellState.composerVisible || shellState.breezemoonVisible || aboutVisible
    // 子页 / 文章详情 / 通知页是整页，只保留返回栏，不显示底部导航。
    // 聊天室翻历史时也收起导航，只留输入栏；要再点 Tab 滚到底，先下滑让底栏出来。
    val browsingChatHistory = shellState.tab == AppTab.Chat && chatHistoryMode && !chatState.requiresLogin
    val pmDetailOpen = conversationState.activePeerId != null
    val showNavBar = !subPageOpen && !detailChrome && !browsingChatHistory && !pmDetailOpen &&
        !notificationsOpen
    // 详情是全局叠层、位于子页之上：点进文章就切返回栏（不必等正文），和当前 tab 无关。
    val showDetailBack = detailChrome
    val chatComposer = shellState.tab == AppTab.Chat && !chatState.requiresLogin &&
        !subPageOpen && !detailChrome

    val title = when {
        // 详情页不再显示顶栏标题（顶部只留返回 / 分享圆钮）。
        showDetailBack -> ""
        // 别人的个人页 / 我的内容列表：整页只有一条返回栏，标题居中。
        viewingUser != null -> userProfileState.profile?.displayName?.takeIf { it.isNotBlank() }
            ?: viewingUser
        viewingMine != null -> viewingMine.title
        // 「我的动态」分区页：标题直接就是分区名，页面里不再重复。
        viewingMySection != null -> viewingMySection.label
        // ── P0-6/11 新子页 ──
        shellState.composerVisible -> when {
            composerFullscreen -> "全屏编辑"
            composerEditing -> "编辑文章"
            else -> "发布文章"
        }
        shellState.breezemoonVisible -> "清风明月"
        aboutVisible -> "关于 FishPiX"
        shellState.settingsVisible -> "设置"
        // 聊天室的标题自己做成了按钮（见下方 leading），这里留空。
        shellState.tab == AppTab.Chat -> ""
        shellState.tab == AppTab.Articles -> "文章"
        shellState.tab == AppTab.Messages ->
            if (conversationState.activePeerId != null) {
                conversationState.activePeerName.ifBlank { "私信" }
            } else {
                "私信"
            }
        shellState.tab == AppTab.Notifications -> if (notificationState.unreadCount > 0) {
            "通知 (${notificationState.unreadCount})"
        } else {
            "通知"
        }
        else -> profileState.profile?.let {
            it.userNickname.ifBlank { it.userName }
        }?.takeIf { it.isNotBlank() } ?: "我的"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 顶栏玻璃带：从屏幕最顶端（y=0）开始，状态栏也在模糊范围内。
        // 文章详情不铺顶栏玻璃带：改成左右两颗悬浮圆钮，正文可以直接滑到按钮底下。
        if (!showDetailBack) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        insets.statusBar + TopBarBandHeight +
                            (if (tabsVisible) PinnedTabsHeight else 0.dp) +
                            (if (searchVisible) SearchFieldHeight else 0.dp) + TopBarFadeZone
                    )
                    .progressiveBlurBackdrop(
                        backdrop = backdrop,
                        active = true,
                        alpha = { 1f },
                        maxRadius = 26.dp,
                    ),
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            if (!showDetailBack) {
            Box(modifier = Modifier.fillMaxWidth()) {
                GlasmioTopBar(
                    title = title,
                    subtitle = null,
                    // 列表页标题靠左，和右侧按钮左右平衡；详情页 / 子页有返回钮，标题居中。
                    style = if (
                        showDetailBack ||
                        subPageOpen ||
                        notificationsOpen ||
                        (shellState.tab == AppTab.Messages && conversationState.activePeerId != null)
                    ) {
                        GlasmioTopBarStyle.Default
                    } else {
                        GlasmioTopBarStyle.TwoLineLeading
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    navigation = when {
                        showDetailBack -> {
                            {
                                GlasmioIconButton(onClick = { articleViewModel.closeDetail() }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        shellState.composerVisible -> {
                            {
                                GlasmioIconButton(
                                    onClick = {
                                        if (composerFullscreen) onComposerExitFullscreen()
                                        else onComposerDismiss()
                                    },
                                ) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = if (composerFullscreen) "退出全屏" else "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        shellState.breezemoonVisible -> {
                            {
                                GlasmioIconButton(onClick = { shellViewModel.setBreezemoonVisible(false) }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        aboutVisible -> {
                            {
                                GlasmioIconButton(onClick = onCloseAbout) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        shellState.settingsVisible -> {
                            {
                                GlasmioIconButton(onClick = { shellViewModel.closeSettings() }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        viewingUser != null -> {
                            {
                                GlasmioIconButton(onClick = {
                                    shellViewModel.closeUser()
                                    onProfileAboveDetailChange(false)
                                }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        viewingMine != null -> {
                            {
                                GlasmioIconButton(onClick = { shellViewModel.closeMine() }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        viewingMySection != null -> {
                            {
                                GlasmioIconButton(onClick = { shellViewModel.closeMySection() }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        shellState.tab == AppTab.Messages && conversationState.activePeerId != null -> {
                            {
                                GlasmioIconButton(onClick = { conversationViewModel?.closeConversation() }) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回私信列表",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        shellState.tab == AppTab.Notifications -> {
                            {
                                GlasmioIconButton(
                                    onClick = { shellViewModel.selectTab(AppTab.Messages) },
                                ) {
                                    SfIcon(
                                        systemName = "chevron.left",
                                        contentDescription = "返回私信",
                                        size = 18.dp,
                                    )
                                }
                            }
                        }
                        else -> null
                    },
                    actions = {
                        if (showDetailBack ||
                            shellState.settingsVisible ||
                            shellState.composerVisible ||
                            aboutVisible
                        ) {
                            // 与左侧返回钮同宽占位：避免切页时右侧按钮先被挤到右边再消失。
                            // 设置 / 发帖 / 关于同样占位，标题才能居中。
                            Spacer(Modifier.size(44.dp))
                        } else if (viewingUser != null) {
                            // 他人主页：右上角只留刷新，关注 / 私信改到页面右下角，避免顶栏挤歪标题。
                            RefreshIconButton(
                                key = RefreshFeedback.KEY_USER,
                                contentDescription = "刷新",
                                onClick = {
                                    userProfileViewModel.loadSection(
                                        userProfileState.section,
                                        force = true,
                                        notify = true,
                                    )
                                },
                            )
                        } else if (subPageOpen) {
                            // 其它子页：右侧留一颗刷新。
                            val subRefreshKey = when {
                                viewingMine != null -> RefreshFeedback.KEY_MY_CONTENT
                                viewingMySection != null -> RefreshFeedback.KEY_MY_SECTION
                                else -> RefreshFeedback.KEY_BREEZEMOON
                            }
                            RefreshIconButton(
                                key = subRefreshKey,
                                contentDescription = "刷新",
                                onClick = {
                                    if (viewingMine != null) {
                                        myContentViewModel.open(viewingMine, force = true, notify = true)
                                    } else if (viewingMySection != null) {
                                        profileViewModel.loadMySection(
                                            viewingMySection,
                                            force = true,
                                            notify = true,
                                        )
                                    } else if (shellState.breezemoonVisible) {
                                        breezemoonViewModel?.load(force = true, notify = true)
                                    }
                                },
                            )
                        } else if (!showDetailBack) {
                            when (shellState.tab) {
                                AppTab.Chat -> {
                                    // 清风明月：不在底部导航里，就在刷新钮旁边开一扇小窗。
                                    GlasmioIconButton(
                                        onClick = { shellViewModel.setBreezemoonVisible(true) },
                                    ) {
                                        SfIcon(
                                            systemName = "wind",
                                            contentDescription = "清风明月",
                                            size = 18.dp,
                                        )
                                    }
                                    // 未登录时刷新没有意义，还容易让人以为「连上了」。
                                    if (!chatState.requiresLogin) {
                                        RefreshIconButton(
                                            key = RefreshFeedback.KEY_CHAT,
                                            contentDescription = "刷新聊天室",
                                            onClick = { chatViewModel.refreshAll(notify = true) },
                                        )
                                    }
                                }
                                AppTab.Articles -> {
                                    GlasmioIconButton(onClick = { shellViewModel.toggleSearch() }) {
                                        SfIcon(
                                            systemName = "magnifyingglass",
                                            contentDescription = "搜索文章",
                                            size = 18.dp,
                                        )
                                    }
                                    RefreshIconButton(
                                        key = RefreshFeedback.KEY_ARTICLES,
                                        contentDescription = "重新加载",
                                        onClick = {
                                            articleViewModel.loadArticles(
                                                articleState.type,
                                                force = true,
                                                notify = true,
                                            )
                                        },
                                    )
                                }
                                AppTab.Messages -> {
                                    if (conversationState.activePeerId == null) {
                                        // 列表右上角：通知入口 + 未读红点；铃铛本体固定，红点叠在角上，避免上下不对称。
                                        Box(contentAlignment = Alignment.Center) {
                                            GlasmioIconButton(
                                                onClick = {
                                                    shellViewModel.selectTab(AppTab.Notifications)
                                                },
                                            ) {
                                                SfIcon(
                                                    systemName = "bell",
                                                    contentDescription = "通知",
                                                    size = 18.dp,
                                                )
                                            }
                                            if (notificationState.unreadCount > 0) {
                                                CountBadge(
                                                    count = notificationState.unreadCount,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = (-4).dp, y = 4.dp),
                                                )
                                            }
                                        }
                                        RefreshIconButton(
                                            key = RefreshFeedback.KEY_CONVERSATIONS,
                                            contentDescription = "刷新会话",
                                            onClick = {
                                                conversationViewModel?.refreshConversations(notify = true)
                                            },
                                        )
                                    }
                                    // 详情页实时靠 WS，右上角刷新多余，不放。
                                }
                                AppTab.Notifications -> {
                                    if (notificationState.unreadCount > 0) {
                                        GlasmioIconButton(
                                            onClick = { notificationViewModel.markAllRead() },
                                        ) {
                                            SfIcon(
                                                systemName = "checkmark.circle",
                                                contentDescription = "全部已读",
                                                size = 18.dp,
                                            )
                                        }
                                    }
                                    RefreshIconButton(
                                        key = RefreshFeedback.KEY_NOTIFICATIONS,
                                        contentDescription = "重新同步",
                                        onClick = {
                                            notificationViewModel.load(
                                                notificationState.category,
                                                force = true,
                                                notify = true,
                                            )
                                        },
                                    )
                                }
                                AppTab.Profile -> {
                                    GlasmioIconButton(onClick = { shellViewModel.openSettings() }) {
                                        SfIcon(
                                            systemName = "gearshape",
                                            contentDescription = "设置",
                                            size = 18.dp,
                                        )
                                    }
                                    RefreshIconButton(
                                        key = RefreshFeedback.KEY_PROFILE,
                                        contentDescription = "刷新资料",
                                        onClick = { profileViewModel.load(notify = true) },
                                    )
                                }
                            }
                        }
                    },
                )

                // 聊天室左上角：状态圆点 + 「聊天室 (在线人数)」做成一颗**玻璃胶囊按钮**，
                // 和右侧那颗刷新钮同一套材质；点开在线用户弹窗。
                // 盖在 GlasmioTopBar 之上（它的 title 传了空串，不会冲突）。
                if (!showDetailBack && !subPageOpen && shellState.tab == AppTab.Chat) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .statusBarsPadding()
                            .height(54.dp)
                            .padding(start = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        GlassSurface(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { shellViewModel.setOnlineSheetVisible(true) },
                            backdrop = backdrop,
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusDot(connection = chatState.connection)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (chatState.onlineTotal > 0) {
                                        "聊天室 (${chatState.onlineTotal})"
                                    } else {
                                        "聊天室"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GlasmioTheme.colors.content,
                                )
                            }
                        }
                    }
                }
            }
            }

            // 分类栏固定在顶栏玻璃带里：列表滚动时它不动，页面可左右滑动切换。
            if (tabsVisible) {
                when (shellState.tab) {
                    AppTab.Articles -> PinnedTabRow(
                        items = ArticleType.entries.map { it to it.label },
                        selected = articleState.type,
                        onSelected = { articleViewModel.loadArticles(it) },
                    )
                    AppTab.Notifications -> PinnedTabRow(
                        items = NotificationCategory.entries.map { it to it.label },
                        selected = notificationState.category,
                        onSelected = { notificationViewModel.load(it) },
                    )
                    else -> Unit
                }
            }

            // 搜索框也固定在玻璃带里：列表滚动时它不跟着走。
            if (searchVisible) {
                val colors = GlasmioTheme.colors
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    PlainTextField(
                        value = articleState.query,
                        onValueChange = { articleViewModel.setQuery(it) },
                        placeholder = "搜索标题、摘要或标签",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth(),
                        trailing = {
                            SfIcon(
                                systemName = "magnifyingglass",
                                contentDescription = null,
                                size = 17.dp,
                                tint = colors.tertiaryContent,
                            )
                        },
                    )
                }
            }
        }

        // 文章详情顶部：只留左返回 / 右分享两颗悬浮玻璃圆钮，无玻璃带、无标题。
        if (showDetailBack) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = insets.statusBar)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlasmioIconButton(
                    onClick = { articleViewModel.closeDetail() },
                    backdrop = backdrop,
                    size = 42.dp,
                ) {
                    SfIcon(
                        systemName = "chevron.left",
                        contentDescription = "返回",
                        size = 18.dp,
                    )
                }
                GlasmioIconButton(
                    onClick = {
                        if (articleState.detail?.summary != null) {
                            shareArticleVisible = true
                        } else {
                            onFlashMessage("文章还在加载，请稍候")
                        }
                    },
                    backdrop = backdrop,
                    size = 42.dp,
                ) {
                    SfIcon(
                        systemName = "square.and.arrow.up",
                        contentDescription = "分享文章",
                        size = 18.dp,
                    )
                }
            }
        }

        if (shareArticleVisible && detailOpen) {
            val summary = articleState.detail?.summary
            if (summary != null) {
                val url = "https://fishpi.cn/article/${summary.id}"
                ArticleShareSheet(
                    title = summary.title,
                    url = url,
                    onCopyLink = {
                        clipboardManager.setText(AnnotatedString(url))
                        onFlashMessage("链接已复制")
                    },
                    onSendToChat = { content -> chatViewModel.shareArticleToChat(content) },
                    onSent = {
                        shareArticleVisible = false
                        onFlashMessage("已发送到聊天室")
                    },
                    onDismiss = { shareArticleVisible = false },
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = insets.bottom),
        ) {
            // 聊天输入栏：玻璃胶囊，浮在消息列表之上；键盘弹起时跟着键盘上移。
            if (chatComposer) {
                // 「回到底部」：Glasmio 原生玻璃圆钮（带库自己的玻璃材质，不用自绘底色 / 投影），
                // 悬在输入栏右上角，右边缘和输入栏里的「+」对齐（外 12dp + 内 6dp = 18dp）。
                // 它必须画在这一层（玻璃层），放进采样层会让 backdrop 递归采样自己。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 18.dp, bottom = 2.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    ChatScrollToBottomButton(
                        visible = chatUnseenCount > 0,
                        count = chatUnseenCount,
                        backdrop = backdrop,
                        onClick = onChatScrollToBottom,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { onComposerMeasured(it.height) },
                ) {
                    ChatComposer(
                        input = chatState.input,
                        sending = chatState.sending,
                        topic = chatState.topic,
                        attachments = chatState.attachments,
                        quotedTopic = chatState.quotedTopic,
                        quotedMessage = chatState.quotedMessage,
                        focusToken = chatState.inputFocusToken,
                        phrases = chatState.phrases,
                        backdrop = backdrop,
                        onInputChange = { chatViewModel.setInput(it) },
                        onPickPhrase = { chatViewModel.insertPhrase(it) },
                        onSend = { chatViewModel.sendMessage() },
                        onClearQuote = { chatViewModel.clearQuote() },
                        onEmoji = onOpenEmoji,
                        onActions = onChatActions,
                        // 点输入框回到打字状态：面板让位给键盘，两者是同一个位置。
                        onInputFocus = {
                            if (composerPanel != ComposerPanel.None) {
                                onTogglePanel(ComposerPanel.None)
                            }
                        },
                        // 点话题 = 引用它：输入栏上方出现可删除的引用条，发送时才拼 `>` 引用。
                        onQuoteTopic = { chatViewModel.quoteTopic(chatState.topic) },
                        onRemoveAttachment = { chatViewModel.removeAttachment(it) },
                        onRetryAttachment = { chatViewModel.retryAttachment(it) },
                    )
                }
            }

            // 输入栏下方那块内嵌面板。它插在这里，所以展开时输入栏自然被顶上去，
            // 效果和弹出输入法完全一致——这是 Dialog 式弹窗做不到的。
            //
            // 三个面板（功能 / 表情 / 输入法）高度统一：都取「见过的最高键盘高度」。
            // 用户在表情 ↔ 键盘之间来回点，输入栏位置基本不动，不会一跳一跳。
            AnimatedVisibility(
                visible = chatComposer && composerPanel != ComposerPanel.None,
                enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(panelHeight)
                        .onSizeChanged { onPanelMeasured(it.height) },
                ) {
                    when (composerPanel) {
                        ComposerPanel.Actions -> ChatActionsPanel(
                            backdrop = backdrop,
                            onPickImages = {
                                onTogglePanel(ComposerPanel.None)
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onTakePhoto = {
                                onTogglePanel(ComposerPanel.None)
                                val uri = newPhotoUri(context)
                                photoUri = uri
                                if (uri != null) cameraLauncher.launch(uri)
                            },
                            onEditTopic = {
                                onTogglePanel(ComposerPanel.None)
                                onEditTopic()
                            },
                            onSendRedPacket = {
                                onTogglePanel(ComposerPanel.None)
                                onShowRedPacketComposer()
                            },
                            onManagePhrases = {
                                onTogglePanel(ComposerPanel.None)
                                onManagePhrases()
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        ComposerPanel.Emoji -> EmojiPickerPanel(
                            state = emojiState,
                            backdrop = backdrop,
                            onPickText = { chatViewModel.appendInput(it) },
                            onPickImage = { name, url -> chatViewModel.addSticker(name, url) },
                            onLoadGroup = { emojiViewModel.loadGroup(it) },
                            onRetry = { emojiViewModel.load(force = true) },
                            onAddFromUri = { uri -> emojiViewModel.addEmojiFromUri(uri) },
                            onDelete = { item -> emojiViewModel.removeEmoji(item) },
                            onFlash = onFlashMessage,
                            modifier = Modifier.fillMaxSize(),
                        )
                        ComposerPanel.None -> Unit
                    }
                }
            }

            // 文章「发帖」：液体玻璃圆钮，必须在玻璃层（采样层会递归采到自己）。
            if (isLoggedIn &&
                shellState.tab == AppTab.Articles &&
                showNavBar &&
                !detailOpen
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 18.dp, bottom = 6.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    GlasmioIconButton(
                        onClick = onComposeArticle,
                        backdrop = backdrop,
                        size = 52.dp,
                    ) {
                        SfIcon(
                            systemName = "square.and.pencil",
                            contentDescription = "发帖",
                            size = 20.dp,
                        )
                    }
                }
            }

            // 清风明月「发布」：同样的玻璃圆钮。
            if (shellState.breezemoonVisible && !breezemoonState.composerVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 18.dp, bottom = 28.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    GlasmioIconButton(
                        onClick = { breezemoonViewModel?.setComposerVisible(true) },
                        backdrop = backdrop,
                        size = 52.dp,
                    ) {
                        SfIcon(
                            systemName = "plus",
                            contentDescription = "发布清风明月",
                            size = 22.dp,
                        )
                    }
                }
            }

            // 他人主页：右下角两颗圆钮（关注 / 发消息），材质跟右上角刷新、发帖豆豆同一套。
            // detailChrome 已在外层按「个人页是否盖住详情」折算；盖住时这里会显示。
            if (viewingUser != null && isLoggedIn && !detailChrome) {
                val profile = userProfileState.profile
                val isSelf = profile != null &&
                    profile.userName.isNotBlank() &&
                    profile.userName.equals(authUserName, ignoreCase = true)
                if (profile != null && !isSelf) {
                    val userId = profile.id
                    val following = followState.followingByUserId[userId] == true
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 18.dp, bottom = 10.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            GlasmioIconButton(
                                onClick = {
                                    if (userId.isNotBlank()) followViewModel?.toggle(userId)
                                },
                                backdrop = backdrop,
                                enabled = followState.busyUserId != userId,
                                size = 52.dp,
                            ) {
                                SfIcon(
                                    systemName = if (following) {
                                        "person.fill.checkmark"
                                    } else {
                                        "person.badge.plus"
                                    },
                                    contentDescription = if (following) "已关注" else "关注",
                                    size = 20.dp,
                                )
                            }
                            GlasmioIconButton(
                                onClick = {
                                    shellViewModel.closeUser()
                                    onProfileAboveDetailChange(false)
                                    shellViewModel.selectTab(AppTab.Messages)
                                    conversationViewModel?.openByUserName(
                                        userName = profile.userName,
                                        displayName = profile.displayName,
                                        avatarUrl = profile.userAvatarUrl,
                                        userId = profile.id,
                                    )
                                },
                                backdrop = backdrop,
                                size = 52.dp,
                            ) {
                                SfIcon(
                                    systemName = "paperplane",
                                    contentDescription = "发消息",
                                    size = 20.dp,
                                )
                            }
                        }
                    }
                }
            }

            // 发帖底栏：左「存草稿 / 取消」、右「发布」，键盘开就藏，绝不顶飞。
            AnimatedVisibility(
                visible = shellState.composerVisible && !composerFullscreen && !insets.imeVisible,
                enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                ) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp)),
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "存草稿",
                                fontSize = 14.sp,
                                color = GlasmioTheme.colors.content,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onComposerSaveDraft)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                            Text(
                                text = "取消",
                                fontSize = 14.sp,
                                color = GlasmioTheme.colors.secondaryContent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onComposerDismiss)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = when {
                                    composerSubmitting -> if (composerEditing) "保存中…" else "发布中…"
                                    composerEditing -> "保存修改"
                                    else -> "发布"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (composerSubmitting) {
                                    GlasmioTheme.colors.tertiaryContent
                                } else {
                                    FishPiColors.OnAccent
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (composerSubmitting) {
                                            GlasmioTheme.colors.systemGray5
                                        } else {
                                            FishPiColors.Accent
                                        },
                                    )
                                    .clickable(enabled = !composerSubmitting, onClick = onComposerSubmit)
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // 子页 / 详情不显示导航；键盘弹起或面板展开时也收起导航，免得挤掉聊天内容。
            // ── 文章详情悬浮操作胶囊：自下而上滑入 / 滑出。
            AnimatedVisibility(
                // 正文还没到时不挂胶囊，避免 opening 阶段空壳闪一下。
                // 个人页盖在详情上时也不挂，否则会穿帮露在个人页底部。
                visible = detailOpen && detailCapsuleVisible && !profileCoveringDetail,
                enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                val commentCount = articleState.detail?.summary?.commentCount ?: 0
                Box(
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    GlassSurface(
                        modifier = Modifier.clip(RoundedCornerShape(26.dp)),
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // 对齐 UniApp：点赞 = thumbs-up，感谢 = heart。
                            DetailCapsuleAction(
                                icon = if (interactionState.vote == "up") {
                                    "hand.thumbsup.fill"
                                } else {
                                    "hand.thumbsup"
                                },
                                tint = if (interactionState.vote == "up") fishPiAccentInk(LocalFishPiDark.current) else null,
                                label = "点赞",
                                contentDescription = "点赞文章",
                                active = interactionState.vote == "up",
                                strongHaptic = true,
                                onClick = { interactionViewModel.toggleVote() },
                            )
                            DetailCapsuleAction(
                                icon = "square.and.pencil",
                                label = "写",
                                contentDescription = "写评论",
                                onClick = onCommentCompose,
                            )
                            DetailCapsuleAction(
                                icon = "bubble.left",
                                label = if (commentCount > 0) "$commentCount" else "评论",
                                contentDescription = "跳到评论",
                                onClick = onCommentJump,
                            )
                            DetailCapsuleAction(
                                icon = if (interactionState.thanked) "heart.fill" else "heart",
                                tint = if (interactionState.thanked) fishPiAccentInk(LocalFishPiDark.current) else null,
                                label = "感谢",
                                contentDescription = "感谢文章",
                                active = interactionState.thanked,
                                strongHaptic = true,
                                onClick = onThankArticleRequest,
                            )
                            DetailCapsuleAction(
                                icon = "face.smiling",
                                label = "表态",
                                contentDescription = "表情表态",
                                onClick = onOpenReactionPicker,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showNavBar && !(chatComposer && (insets.imeVisible ||
                    composerPanel != ComposerPanel.None)),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                // 实测一次真实高度就够（导航胶囊高度固定）；收起动画期间高度会变矮，
                // 取最大值避免底部留白跟着动画抖。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { onNavBarMeasured(it.height) },
                ) {
                    GlasmioNavigationBar(
                        items = tabs,
                        selectedKey = shellState.tab,
                        onSelected = { shellViewModel.selectTab(it) },
                        onReselect = onTabReselect,
                        onExpand = {},
                        compactProgress = compactProgress,
                        compactSize = 48.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/**
 * 「回到底部」圆钮：Glasmio 原生玻璃按钮，不用自绘底色 / 投影。
 *
 * 单独抽出来是为了能在里面用 `AnimatedVisibility`：直接写在输入栏那个 `Column` 里
 * 会命中 `ColumnScope.AnimatedVisibility`，被 DSL scope 检查拒掉。
 */
@Composable
private fun ChatScrollToBottomButton(
    visible: Boolean,
    count: Int,
    backdrop: io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop,
    onClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(120)),
    ) {
        GlasmioIconButton(
            onClick = onClick,
            backdrop = backdrop,
            size = 40.dp,
        ) {
            SfIcon(
                systemName = "chevron.down",
                contentDescription = "$count 条新消息，回到最新",
                size = 17.dp,
            )
        }
    }
}

/**
 * 聊天输入栏。
 *
 * 不用 `GlasmioTextField`：它固定 52dp 高、自带一条分组分隔线，
 * 放进输入栏会在输入框上方留一条横线。这里是玻璃胶囊 + 自绘多行输入框。
 *
 * 有话题时，话题行放在同一块玻璃里、输入行上方，中间一条淡分隔线；
 * 没有话题就只剩输入行，不会像之前那样在输入框外面飘一条独立灰字。
 *
 * 输入「鸽」等口令前缀时，上方浮出口令联想，点选整段填入。
 */
private fun matchChatPhraseSuggestions(input: String, phrases: List<String>): List<String> {
    val query = input.trimStart()
    if (query.isEmpty() || phrases.isEmpty()) return emptyList()
    return phrases.filter { phrase ->
        phrase != query && phrase.startsWith(query)
    }
}

@Composable
private fun ChatComposer(
    input: String,
    sending: Boolean,
    topic: String,
    attachments: List<ChatAttachment>,
    /** 待发送的引用话题；非空时输入栏上方显示一条可删除的引用条。 */
    quotedTopic: String?,
    /** 长按消息引用；与话题引用互斥，对齐 UniApp quote-indicator。 */
    quotedMessage: ChatMessage?,
    /** 外部递增（如 @ 某人）时重新抢焦点并弹键盘。 */
    focusToken: Int = 0,
    /** 用户自定义口令候选；输入前缀时浮在上方。 */
    phrases: List<String> = emptyList(),
    backdrop: io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop,
    onInputChange: (String) -> Unit,
    /** 点口令联想：整段写入并聚焦。 */
    onPickPhrase: (String) -> Unit = {},
    onSend: () -> Unit,
    onClearQuote: () -> Unit,
    onEmoji: () -> Unit,
    onActions: () -> Unit,
    onInputFocus: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onRetryAttachment: (String) -> Unit,
    onQuoteTopic: () -> Unit,
) {
    var refocusToken by remember { mutableIntStateOf(0) }
    // 点发送后要保住键盘：发送钮可能抢焦点，成功清空后又会把「发送」换成「+」。
    var keepKeyboardAfterSend by remember { mutableStateOf(false) }
    val sendAndKeepKeyboard = {
        keepKeyboardAfterSend = true
        onSend()
        refocusToken += 1
    }
    // sending true→false：输入被清空 / 按钮重组，再拉一次焦点。
    LaunchedEffect(sending) {
        if (!sending && keepKeyboardAfterSend) {
            keepKeyboardAfterSend = false
            delay(32)
            refocusToken += 1
        }
    }
    val phraseSuggestions = remember(input, phrases) { matchChatPhraseSuggestions(input, phrases) }
    val colors = GlasmioTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        if (phraseSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                phraseSuggestions.forEach { phrase ->
                    Text(
                        text = phrase,
                        fontSize = 13.sp,
                        color = colors.content,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.elevatedBackground)
                            .clickable { onPickPhrase(phrase) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .heightIn(min = 52.dp),
            backdrop = backdrop,
            shape = RoundedCornerShape(26.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
            ChatTopicRow(topic = topic, onQuote = onQuoteTopic)
            if (topic.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(0.5.dp)
                        .background(GlasmioTheme.colors.content.copy(alpha = 0.12f)),
                )
            }
            // 引用条：话题或消息二选一；发送时才拼 `>`，输入框始终干净。
            // 消息引用文案对齐 UniApp「引用: @userName」。
            when {
                quotedMessage != null -> {
                    val name = quotedMessage.authorName.ifBlank { quotedMessage.authorUserName }
                        .ifBlank { "匿名" }
                    val preview = remember(quotedMessage.content) {
                        parseQuotePreview(quotedMessage.content)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "引用 @$name",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = fishPiAccentInk(LocalFishPiDark.current),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        if (preview.text.isNotBlank() || preview.images.isNotEmpty()) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                preview.images.forEach { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "引用图片",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.systemGray5),
                                    )
                                }
                                if (preview.text.isNotBlank()) {
                                    Text(
                                        text = preview.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 12.sp,
                                        color = colors.secondaryContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        GlasmioIconButton(
                            onClick = onClearQuote,
                            modifier = Modifier.size(30.dp),
                        ) {
                            SfIcon(systemName = "xmark", contentDescription = "取消引用", fontSize = 12.sp)
                        }
                    }
                }
                quotedTopic != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "引用话题",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = fishPiAccentInk(LocalFishPiDark.current),
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(
                            text = quotedTopic,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 12.sp,
                            color = colors.secondaryContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        GlasmioIconButton(
                            onClick = onClearQuote,
                            modifier = Modifier.size(30.dp),
                        ) {
                            SfIcon(systemName = "xmark", contentDescription = "取消引用", fontSize = 12.sp)
                        }
                    }
                }
            }
            // 待发送的图片压在输入框上方：选完立刻能看见，上传失败也还能重试。
            AttachmentStrip(
                attachments = attachments,
                onRemove = onRemoveAttachment,
                onRetry = onRetryAttachment,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                GlasmioIconButton(
                    onClick = onEmoji,
                    modifier = Modifier.size(40.dp),
                ) {
                    SfIcon(
                        systemName = "face.smiling",
                        contentDescription = "表情",
                        size = 20.dp,
                    )
                }
                PlainTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = "发消息…",
                    // 发送中也别禁用：enabled=false 会丢焦点，键盘必收。
                    // 防连点靠右侧发送钮的 enabled=!sending。
                    singleLine = false,
                    maxLines = 4,
                    // 输入框里 `:smile:` 画成 😄，实际文本仍是短码（发出去与网页端一致）。
                    visualTransformation = EmojiDisplayTransformation,
                    // 发完还可能继续打，键盘别收；回车只换行，发送靠右侧按钮。
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    // 本地 token：发完保键盘；外部 focusToken：@ 完立刻聚焦弹键盘。
                    refocusToken = refocusToken + focusToken,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                        .onFocusChanged { if (it.isFocused) onInputFocus() },
                )
                // 空输入且没选图时右侧是「+」；只要有点内容就换成发送。
                // 图还在上传时按钮也可点——点了会提示「等它们传完」，比一个灰着的按钮更好懂。
                // 有文字、有图或有引用就换发送键（引用=一条待发内容，和输入文字同权）。
                val hasContent = input.isNotBlank() ||
                    attachments.isNotEmpty() ||
                    !quotedTopic.isNullOrBlank() ||
                    quotedMessage != null
                if (!hasContent) {
                    GlasmioIconButton(
                        onClick = onActions,
                        enabled = !sending,
                        modifier = Modifier
                            .size(40.dp)
                            .focusProperties { canFocus = false },
                    ) {
                        SfIcon(
                            systemName = "plus",
                            contentDescription = "聊天室功能",
                            size = 17.dp,
                        )
                    }
                } else {
                    GlasmioIconButton(
                        onClick = sendAndKeepKeyboard,
                        enabled = !sending,
                        modifier = Modifier
                            .size(40.dp)
                            .focusProperties { canFocus = false },
                    ) {
                        SfIcon(
                            systemName = "arrow.up",
                            contentDescription = "发送",
                            size = 17.dp,
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * 评论输入弹层（P0-4）。
 *
 * 对齐 UniApp `detail.vue`：工具栏「图片 / 表情」；
 * 系统表情插 `:alias:`，图片表情 / 相册图插 `![…](url)`（Android 评论走 Markdown）。
 * 传图成功后自动提交（同 UniApp handleImageUpload）。
 */
@Composable
private fun CommentInputSheet(
    replyTo: Comment?,
    posting: Boolean,
    uploadingImage: Boolean,
    anonymous: Boolean,
    error: String?,
    emojiState: EmojiUiState,
    onAnonymousChange: (Boolean) -> Unit,
    onCancelReply: () -> Unit,
    onUploadImage: suspend (Uri) -> String,
    onEnsureEmoji: () -> Unit,
    onLoadEmojiGroup: (String) -> Unit,
    onRetryEmoji: () -> Unit,
    onAddEmojiFromUri: suspend (Uri) -> String,
    onDeleteEmoji: suspend (com.fishpix.app.data.EmojiItem) -> String,
    onEmojiFlash: (String) -> Unit = {},
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    // 不按 replyTo.id 重置：点「取消回复」或换回复对象时已写的内容不能被清掉。
    var draft by remember { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    // 收起表情面板时递增，让输入框重新拿焦点并把键盘弹回来。
    var refocusToken by remember { mutableIntStateOf(0) }
    val busy = posting || uploadingImage

    fun submit(text: String = draft) {
        if (busy || text.isBlank()) return
        onSubmit(text)
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val md = onUploadImage(uri)
                val next = draft + md
                draft = next
                // UniApp：插图后内容非空就直接发。
                submit(next)
            } catch (_: Exception) {
                // 错误已写进 commentState.error
            }
        }
    }

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = if (replyTo != null) "回复评论" else "写评论",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (replyTo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.systemGray5)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "回复 @${replyTo.authorName.ifBlank { "匿名用户" }}：" +
                            replyTo.content.take(40),
                        fontSize = 12.sp,
                        color = colors.secondaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "取消",
                        fontSize = 12.sp,
                        color = fishPiAccentInk(LocalFishPiDark.current),
                        modifier = Modifier
                            .clickable(onClick = onCancelReply)
                            .padding(start = 8.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            PlainTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    if (showEmoji) showEmoji = false
                },
                placeholder = if (replyTo != null) "说点什么，回复对方…" else "说点什么…",
                enabled = !busy,
                singleLine = false,
                minLines = 4,
                maxLines = 12,
                autoFocus = true,
                autoFocusDelayMs = 320L,
                refocusToken = refocusToken,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                onFocus = { if (showEmoji) showEmoji = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.systemGray5)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(10.dp))
            // 工具栏：左图/表情 + 匿名，右取消/发布 —— 对齐 UniApp comment-toolbar。
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.systemGray5)
                        .clickable(enabled = !busy) {
                            showEmoji = false
                            imagePicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    SfIcon(
                        systemName = "photo",
                        contentDescription = "上传图片",
                        size = 18.dp,
                        tint = colors.secondaryContent,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (showEmoji) FishPiColors.Accent.copy(alpha = 0.28f)
                            else colors.systemGray5,
                        )
                        .clickable(enabled = !busy) {
                            if (showEmoji) {
                                showEmoji = false
                                // 收起表情后把焦点还给输入框，键盘跟着回来（否则点输入框无反应）。
                                refocusToken++
                            } else {
                                keyboard?.hide()
                                onEnsureEmoji()
                                showEmoji = true
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    SfIcon(
                        systemName = "face.smiling",
                        contentDescription = "表情",
                        size = 18.dp,
                        tint = if (showEmoji) fishPiAccentInk(LocalFishPiDark.current) else colors.secondaryContent,
                    )
                }
                Text(
                    text = if (anonymous) "匿名 · 开" else "匿名 · 关",
                    fontSize = 12.sp,
                    color = if (anonymous) fishPiAccentInk(LocalFishPiDark.current) else colors.secondaryContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (anonymous) FishPiColors.Accent.copy(alpha = 0.28f) else colors.systemGray5,
                        )
                        .clickable(enabled = !busy) { onAnonymousChange(!anonymous) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "取消",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 14.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.systemGray5)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(8.dp))
                PlainPillButton(
                    text = when {
                        uploadingImage -> "上传中…"
                        posting -> "发布中…"
                        else -> "发布"
                    },
                    onClick = { submit() },
                    enabled = !busy && draft.isNotBlank(),
                )
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (showEmoji) {
                Spacer(Modifier.height(8.dp))
                EmojiPickerBody(
                    state = emojiState,
                    onPickText = { token ->
                        draft += token
                        showEmoji = false
                    },
                    onPickImage = { name, url ->
                        draft += "![${name.ifBlank { "表情" }}]($url)"
                        showEmoji = false
                    },
                    onLoadGroup = onLoadEmojiGroup,
                    onRetry = onRetryEmoji,
                    onAddFromUri = onAddEmojiFromUri,
                    onDelete = onDeleteEmoji,
                    onFlash = onEmojiFlash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MinPanelHeight),
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/**
 * 表态选择弹层（P0-5）：一行大号 emoji，点选后按目标（文章 / 评论）提交。
 */
@Composable
private fun ReactionPickerSheet(
    options: List<com.fishpix.app.data.ReactionItem>,
    onPick: (com.fishpix.app.data.ReactionItem) -> Unit,
    onDismiss: () -> Unit,
) {
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "选择表态",
        visible = true,
        fitContent = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                options.forEach { item ->
                    FeedbackPressable(
                        onClick = { onPick(item) },
                        strongHaptic = true,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                    ) {
                        Text(
                            text = item.emoji,
                            fontSize = 28.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** 详情悬浮胶囊里的单个动作：图标 +（可选）计数，点击区域 44dp 以上。 */
@Composable
private fun DetailCapsuleAction(
    icon: String,
    onClick: () -> Unit,
    tint: Color? = null,
    label: String? = null,
    contentDescription: String = icon,
    active: Boolean = false,
    strongHaptic: Boolean = false,
) {
    val colors = GlasmioTheme.colors
    FeedbackPressable(
        onClick = onClick,
        active = active,
        strongHaptic = strongHaptic,
        modifier = Modifier.clip(RoundedCornerShape(22.dp)),
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (active) {
                        Modifier.background(FishPiColors.AccentSoft, RoundedCornerShape(22.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            SfIcon(
                systemName = icon,
                contentDescription = contentDescription,
                size = 17.dp,
                tint = tint ?: colors.content,
            )
            if (label != null) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    color = tint ?: colors.secondaryContent,
                )
            }
        }
    }
}


private data class QuotePreviewParts(val images: List<String>, val text: String)

/** 输入框上方的引用条：图片消息显示缩略图，其余 Markdown 剥成纯文字摘要。 */
private fun parseQuotePreview(content: String): QuotePreviewParts {
    val normalized = com.fishpix.app.data.EmojiShortcodes.expandImageShortcodes(
        normalizeRichText(content)
    )
    val imagePattern = Regex("""!\[[^\]]*]\(([^)\s]+)\)""")
    val images = imagePattern.findAll(normalized)
        .map { absoluteUrl(it.groupValues[1]) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(2)
        .toList()
    val text = normalized
        .replace(Regex("""(?m)^(?:#{1,6}\s+)?引用\s+@.*$"""), "")
        .replace(Regex("""(?m)^>\s?"""), "")
        .replace(imagePattern, "")
        .replace(Regex("""\[([^\]]*)]\([^)]*\)"""), "$1")
        .replace(Regex("""<[^>]*>"""), "")
        .replace(Regex("""[#*_`~]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .take(48)
    return QuotePreviewParts(images = images, text = text)
}
