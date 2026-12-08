package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fishpix.app.data.MeProfile
import com.fishpix.app.state.MineSection
import com.fishpix.app.state.ProfileUiState
import com.fishpix.app.state.UserSection
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/**
 * 我的 —— 个人主页，不是设置页。
 *
 * 之前只有「当前账号 / 登录状态 / 外观」三行，等于把个人中心做成了设置。
 * 现在按接口真实字段展开：
 *  - /api/v3/me：昵称、用户名、编号、角色、简介、城市、积分、累计在线
 *  - /api/v3/users/{userName}：cardBg 个性封面
 *  - /api/v3/me/checkin：今日是否已签、活跃度、连续天数
 *  - /api/v3/me/medals：勋章
 */
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    contentPadding: PaddingValues,
    onLogin: () -> Unit,
    onRefresh: () -> Unit,
    onOpenMine: (MineSection) -> Unit = {},
    onOpenMySection: (UserSection) -> Unit = {},
    /** P1：领取昨日活跃度奖励（签到是活跃度自动完成，不提供手动按钮）。 */
    onClaimReward: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.requiresLogin) {
        EmptyPanel(
            title = "登录后查看个人主页",
            description = "个人资料、积分、签到与勋章需要登录才能读取",
            modifier = modifier.fillMaxSize(),
            systemName = "person.crop.circle",
            actionText = "去登录",
            onAction = onLogin,
        )
        return
    }

    val profile = state.profile
    if (profile == null) {
        if (state.loading) {
            LoadingPanel(message = "正在读取个人资料…", modifier = modifier.fillMaxSize())
        } else {
            ErrorPanel(
                message = state.error ?: "暂时读不到个人资料",
                onAction = onRefresh,
                modifier = modifier.fillMaxSize(),
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item { ProfileHero(profile) }
        item { ProfileStats(profile, state) }
        item {
            CheckinCard(
                state = state,
                rewardBusy = state.rewardBusy,
                onClaimReward = onClaimReward,
            )
        }
        if (state.medals.isNotEmpty()) {
            item {
                GlasmioSectionTitle("勋章")
                MedalsCard(state)
            }
        }
        // 13 个功能入口原先是两组长列表（5 + 8 行），把外观 / 退出登录顶到几屏外。
        // 改成两组四列宫格，各占两行；设置区只留真正能操作的「外观 / 退出登录」。
        // 五个动态入口各自开一个整页列表，不复用通用用户页的五个 tab。
        item {
            GlasmioSectionTitle("我的动态")
            ProfileFeatureGrid(
                features = UserSection.entries.map { section ->
                    ProfileFeature(
                        label = section.label,
                        icon = when (section) {
                            UserSection.Articles -> "doc.text"
                            UserSection.Breezemoons -> "bubble.left"
                            UserSection.Comments -> "bubble.left.and.bubble.right"
                            UserSection.Followers -> "person.2"
                            UserSection.Following -> "person.crop.circle.badge.plus"
                        },
                        onClick = { onOpenMySection(section) },
                    )
                },
            )
        }

        item {
            GlasmioSectionTitle("我的内容")
            ProfileFeatureGrid(
                features = MineSection.entries.map { section ->
                    ProfileFeature(
                        label = section.title,
                        icon = section.systemName,
                        onClick = { onOpenMine(section) },
                    )
                },
            )
        }
    }
}

/** 封面（cardBg）+ 头像压边 + 昵称 + 用户名编号 + 角色 + 简介 + 城市与在线时长。 */
@Composable
private fun ProfileHero(profile: MeProfile) {
    val colors = GlasmioTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(colors.elevatedBackground),
    ) {
        if (profile.cardBg.isNotBlank()) {
            AsyncImage(
                model = profile.cardBg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(colors.systemGray5),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(colors.systemGray5),
            )
        }

        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Avatar(
                url = profile.userAvatarUrl,
                name = profile.userNickname.ifBlank { profile.userName },
                size = 76.dp,
                modifier = Modifier
                    .offset(y = (-38).dp)
                    .clip(CircleShape)
                    .background(colors.elevatedBackground)
                    .padding(4.dp),
            )
            Spacer(Modifier.height((-30).dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = colors.content,
                )
                Spacer(Modifier.width(8.dp))
                // 在线状态来自公开资料接口的 userOnlineFlag
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (profile.online) Color(0xFF34C759) else colors.tertiaryContent
                        ),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (profile.online) "在线" else "离线",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = colors.tertiaryContent,
                )
            }

            Text(
                text = listOf(
                    "@${profile.userName}".takeIf { profile.userName.isNotBlank() },
                    "No.${profile.userNo}".takeIf { profile.userNo.isNotBlank() },
                ).filterNotNull().joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                fontSize = 13.5.sp,
                color = colors.tertiaryContent,
                modifier = Modifier.padding(top = 2.dp),
            )

            if (profile.userRole.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 9.dp),
                ) {
                    Badge(text = profile.userRole)
                    if (profile.isAdmin) Badge(text = "管理员", tone = BadgeTone.Danger)
                }
            }

            if (profile.userIntro.isNotBlank()) {
                Text(
                    text = profile.userIntro,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(top = 11.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
            ) {
                if (profile.userCity.isNotBlank()) {
                    MetaLine("location", profile.userCity)
                }
                MetaLine("clock", "累计在线 ${formatOnlineMinutes(profile.onlineMinute)}")
                if (profile.userUrl.isNotBlank()) {
                    MetaLine("link", profile.userUrl)
                }
            }
        }
    }
}

@Composable
private fun MetaLine(systemName: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SfIcon(
            systemName = systemName,
            contentDescription = null,
            size = 13.dp,
            tint = GlasmioTheme.colors.tertiaryContent,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.5.sp,
            color = GlasmioTheme.colors.tertiaryContent,
        )
    }
}

/**
 * 三指标：积分 / 连续签到 / 勋章数。
 * 不放「累计在线」和「角色」——它们已经在上面的 hero 里出现过，重复会显得凑数。
 */
@Composable
private fun ProfileStats(profile: MeProfile, state: ProfileUiState) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.elevatedBackground)
            .padding(vertical = 15.dp),
    ) {
        StatCell(formatCount(profile.userPoint), "积分", Modifier.weight(1f))
        StatCell("${state.checkin.streak} 天", "连续签到", Modifier.weight(1f))
        StatCell("${state.medals.size}", "勋章", Modifier.weight(1f))
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = GlasmioTheme.colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 12.sp,
            color = GlasmioTheme.colors.tertiaryContent,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/**
 * 签到卡：连续天数 + 活跃度进度条 + 昨日奖励领取。
 * 签到靠活跃度自动完成，不提供「点击签到」。
 */
@Composable
private fun CheckinCard(
    state: ProfileUiState,
    rewardBusy: Boolean,
    onClaimReward: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val checkin = state.checkin
    val ratio = (checkin.liveness / checkin.threshold.coerceAtLeast(1))
        .coerceIn(0.0, 1.0)
        .toFloat()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.elevatedBackground)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SfIcon(
                systemName = "flame",
                contentDescription = null,
                size = 18.dp,
                tint = colors.content,
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = "连续签到 ${checkin.streak} 天",
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (checkin.checkedIn) "今日已签" else "未满自动签到",
                style = MaterialTheme.typography.labelMedium,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.secondaryContent,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.systemGray5)
                    .padding(horizontal = 13.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(13.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.systemGray5),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (checkin.checkedIn) FishPiColors.Accent else colors.content,
                    ),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "活跃度 ${"%.0f".format(checkin.liveness)}%",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                color = colors.tertiaryContent,
            )
            Text(
                text = "满 ${checkin.threshold}% 自动签到",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 12.5.sp,
                color = colors.tertiaryContent,
            )
        }
        // ── P1：昨日活跃度奖励 ──
        state.yesterdayReward?.let { reward ->
            if (reward.amount > 0 && (reward.claimable || !reward.claimed)) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.systemGray5.copy(alpha = 0.55f))
                        .clickable(enabled = !rewardBusy && !reward.claimed, onClick = onClaimReward)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SfIcon(
                        systemName = "gift",
                        contentDescription = null,
                        size = 15.dp,
                        tint = colors.secondaryContent,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            rewardBusy -> "领取中…"
                            reward.claimed -> "昨日奖励已领取"
                            else -> "昨日活跃度奖励 ${reward.amount} 积分，点击领取"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (reward.claimed) colors.tertiaryContent else colors.content,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MedalsCard(state: ProfileUiState) {
    val colors = GlasmioTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.elevatedBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // 本人页走 /me/medals/image，隐藏勋章也能出图。
        state.medals.take(5).forEach { medal ->
            MedalImage(medal = medal, height = 28.dp)
        }
    }
}

/** 一个宫格入口：图标 + 一行短标题。 */
private data class ProfileFeature(
    val label: String,
    val icon: String,
    val onClick: () -> Unit,
)

/**
 * 四列宫格入口。比一长列 GlasmioListRow 紧凑得多——13 个入口原来要滚三屏，
 * 现在两组各两行就能看全，「外观 / 退出登录」紧跟其后。
 */
@Composable
private fun ProfileFeatureGrid(features: List<ProfileFeature>) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.elevatedBackground)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        features.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { feature ->
                    ProfileFeatureCell(feature, modifier = Modifier.weight(1f))
                }
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ProfileFeatureCell(feature: ProfileFeature, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = feature.onClick)
            .padding(vertical = 11.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.systemGray5),
            contentAlignment = Alignment.Center,
        ) {
            SfIcon(
                systemName = feature.icon,
                contentDescription = null,
                size = 20.dp,
                tint = colors.content,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = feature.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.5.sp,
            color = colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
