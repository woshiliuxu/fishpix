package com.fishpix.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fishpix.app.R
import com.fishpix.app.state.AuthUiState
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 登录 / 注册共用氛围底：跟系统浅深色，两团淡光晕。
 * 不再铺整屏品牌水印——中间大 logo 会抢焦点，表单也显得被压着。
 */
@Composable
fun AuthAmbientBackground(modifier: Modifier = Modifier) {
    val dark = LocalFishPiDark.current
    val base = fishPiBackdropColor()
    val glowA = if (dark) FishPiColors.Accent.copy(alpha = 0.14f) else FishPiColors.AccentSoft
    val glowB = if (dark) Color(0x33FFFFFF) else Color(0x22FFFFFF)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(base),
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .offset(x = (-60).dp, y = (-40).dp)
                .align(Alignment.TopStart)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(glowA, Color.Transparent)),
                ),
        )
        Box(
            modifier = Modifier
                .size(320.dp)
                .offset(x = 40.dp, y = 80.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(glowB, Color.Transparent)),
                ),
        )
    }
}

@Composable
fun AuthBrandHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand),
            contentDescription = null,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = colors.content,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                color = colors.secondaryContent,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
fun AuthPrimaryButton(
    text: String,
    loadingText: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = GlasmioTheme.colors
    val isDark = LocalFishPiDark.current
    val clickable = enabled && !loading
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                when {
                    !clickable -> colors.systemGray5
                    isDark -> FishPiColors.OwnBubbleDark
                    else -> FishPiColors.OwnBubble
                },
            )
            .clickable(enabled = clickable, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (loading) loadingText else text,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (!clickable) {
                colors.tertiaryContent
            } else if (isDark) {
                FishPiColors.OwnBubbleTextDark
            } else {
                FishPiColors.OwnBubbleText
            },
        )
    }
}

/**
 * 登录页。
 *
 * 氛围底 + 品牌区 + 圆角表单卡。`mfaCode` 对应 POST /auth/login，未绑定可留空。
 */
@Composable
fun LoginScreen(
    state: AuthUiState,
    onLogin: (String, String, String) -> Unit,
    onGuest: () -> Unit,
    onClearError: () -> Unit,
    onSwitchAccount: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mfaCode by remember { mutableStateOf("") }
    val colors = GlasmioTheme.colors
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        AuthAmbientBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部留白加大，整块表单视觉上落在中上部，别贴状态栏。
            Spacer(Modifier.height(96.dp))
            AuthBrandHeader(
                title = "摸鱼派",
                subtitle = "登录后进入聊天室与文章",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))

            val savedAccounts = state.accounts.filterNot { it.isActive }
            if (savedAccounts.isNotEmpty()) {
                Text(
                    text = "本机已保存的账号",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryContent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.elevatedBackground),
                ) {
                    savedAccounts.forEachIndexed { index, account ->
                        if (index > 0) AuthFieldDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = { onSwitchAccount(account.userName) })
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Avatar(
                                url = account.avatarUrl,
                                name = account.userName,
                                size = 36.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = account.userName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.content,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "或使用密码登录另一个账号",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.tertiaryContent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.elevatedBackground),
            ) {
                AuthFieldRow(
                    label = "账号",
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "用户名或邮箱",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    autoFocus = true,
                )
                AuthFieldDivider()
                AuthFieldRow(
                    label = "密码",
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "登录密码",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                )
                AuthFieldDivider()
                AuthFieldRow(
                    label = "两步验证",
                    value = mfaCode,
                    onValueChange = { mfaCode = it.filter(Char::isDigit).take(6) },
                    placeholder = "6 位验证码，未绑定可留空",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onLogin(name, password, mfaCode) },
                    ),
                    highlighted = state.mfaRequired,
                )
            }

            Text(
                text = if (state.mfaRequired) {
                    "账号已启用两步验证，请填写认证器上的 6 位验证码。"
                } else {
                    "密码以 MD5 摘要传输，登录状态加密保存在本机。"
                },
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = if (state.mfaRequired) FishPiColors.AccentInk else colors.tertiaryContent,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            )

            state.error?.let { message ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FishPiColors.DangerSoft)
                        .clickable(onClick = onClearError)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    SfIcon(
                        systemName = "exclamationmark.triangle",
                        contentDescription = null,
                        size = 17.dp,
                        tint = FishPiColors.DangerInk,
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = FishPiColors.DangerInk,
                    )
                }
            }

            if (state.captchaRequired) {
                Text(
                    text = "若持续提示人机验证，请先在新版网页端完成一次验证。",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.5.sp,
                    color = colors.tertiaryContent,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .padding(bottom = 12.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
            AuthPrimaryButton(
                text = "登录",
                loadingText = "正在登录…",
                loading = state.loading,
                onClick = { onLogin(name, password, mfaCode) },
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "以游客身份浏览文章",
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                color = colors.secondaryContent,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onGuest)
                    .padding(vertical = 10.dp),
            )
            // 应用内注册依赖人机验证 SDK，暂未接入也无法自测；对齐 UniApp：跳官网注册。
            Text(
                text = "没有账号？去网页注册",
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (LocalFishPiDark.current) FishPiColors.AccentDark else FishPiColors.AccentInk,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        android.widget.Toast
                            .makeText(
                                context,
                                "请到摸鱼派官网完成注册（含人机验证）",
                                android.widget.Toast.LENGTH_LONG,
                            )
                            .show()
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    // 带邀请码：新用户与邀请人各得 200 积分。
                                    android.net.Uri.parse("https://fishpi.cn/register?r=otis1026"),
                                ),
                            )
                        }
                    }
                    .padding(vertical = 10.dp),
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun AuthFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    highlighted: Boolean = false,
    autoFocus: Boolean = false,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 15.sp,
            color = if (highlighted) FishPiColors.AccentInk else colors.content,
            modifier = Modifier.width(76.dp),
        )
        PlainTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            autoFocus = autoFocus,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun AuthFieldDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.5.dp)
            .background(GlasmioTheme.colors.separator),
    )
}
