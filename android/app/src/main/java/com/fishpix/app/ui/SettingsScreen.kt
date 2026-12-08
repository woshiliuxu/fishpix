package com.fishpix.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fishpix.app.BuildConfig
import com.fishpix.app.data.AccountBrief
import com.fishpix.app.data.RenderQuality
import com.fishpix.app.data.ThemeMode
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/**
 * 设置页。从「我的」右上角齿轮进入，是整页子页（顶栏由主壳给，标题「设置」）。
 *
 * 个人页只留资料 / 勋章 / 动态与内容入口，能改配置的都收在这里，
 * 免得设置项把个人页顶到几屏之外。
 */
@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    renderQuality: RenderQuality,
    onRenderQualitySelected: (RenderQuality) -> Unit,
    onLogout: () -> Unit,
    /** 进入「关于 FishPiX」页（P0-11）。 */
    onOpenAbout: () -> Unit = {},
    accounts: List<AccountBrief> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    // ── P1：聊天小尾巴（弹窗本体在主壳 overlayContent，这里只发起） ──
    tailEnabled: Boolean = false,
    onEditTail: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            GlasmioSectionTitle("账号")
            GlasmioGroupedList(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                accounts.forEachIndexed { index, account ->
                    GlasmioListRow(
                        title = account.userName,
                        detail = if (account.isActive) "当前" else "切换",
                        subtitle = if (account.isActive) {
                            "正在使用 · 退出登录会移出本机"
                        } else {
                            "轻点切换到此账号"
                        },
                        showTopSeparator = index > 0,
                        showDisclosure = !account.isActive,
                        onClick = {
                            if (!account.isActive) onSwitchAccount(account.userName)
                        },
                    )
                }
                GlasmioListRow(
                    title = "添加账号",
                    subtitle = "登录另一个摸鱼派账号，可随时切换",
                    showTopSeparator = accounts.isNotEmpty(),
                    showDisclosure = true,
                    onClick = onAddAccount,
                )
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            GlasmioSectionTitle("外观")
            PlainSegmentedControl(
                items = ThemeMode.entries.map { it to it.label },
                selected = themeMode,
                onSelected = onThemeModeSelected,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item {
            GlasmioSectionTitle("流畅度")
            PlainSegmentedControl(
                items = RenderQuality.entries.map { it to it.label },
                selected = renderQuality,
                onSelected = onRenderQualitySelected,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            // 只讲效果，不讲实现：用户要知道的是「会不会卡、费不费电、好不好看」。
            Text(
                text = renderQuality.hint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryContent,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }
        item {
            GlasmioSectionTitle("聊天")
            GlasmioGroupedList(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                GlasmioListRow(
                    title = "聊天小尾巴",
                    detail = if (tailEnabled) "已开启" else "关闭",
                    subtitle = if (tailEnabled) "发送消息时自动带上小尾巴引用块" else "发送消息时不附加任何内容",
                    showTopSeparator = false,
                    showDisclosure = true,
                    onClick = onEditTail,
                )
            }
        }
        item {
            GlasmioSectionTitle("关于")
            GlasmioGroupedList(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                GlasmioListRow(
                    title = "版本",
                    detail = BuildConfig.VERSION_NAME,
                    showTopSeparator = false,
                    showDisclosure = false,
                )
                GlasmioListRow(
                    title = "关于 FishPiX",
                    showTopSeparator = true,
                    showDisclosure = true,
                    onClick = onOpenAbout,
                )
            }
        }
        item {
            Spacer(Modifier.height(24.dp))
            GlasmioGroupedList(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                GlasmioListRow(
                    title = "退出登录",
                    titleColor = colors.destructive,
                    titleAlignment = TextAlign.Center,
                    showTopSeparator = false,
                    showDisclosure = false,
                    onClick = onLogout,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
