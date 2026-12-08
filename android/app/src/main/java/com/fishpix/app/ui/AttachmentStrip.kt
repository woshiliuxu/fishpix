package com.fishpix.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fishpix.app.state.AttachmentState
import com.fishpix.app.state.ChatAttachment
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * 待发送图片条：横着排一行小缩略图，压在输入框上方。
 *
 * 为什么先预览再上传：上传一张几 MB 的图在城市网络下要好几秒，
 * 让用户盯着一个「上传中」的转圈等，不如立刻看见自己选的图，边传边打字。
 *
 * 三种状态各自有不同的可见反馈：
 * - 处理 / 上传中：压一层暗色 + 细进度环
 * - 失败：压暗色 + 一个感叹号，点整张图重试（不再单独放一个「重试」按钮，太挤）
 * - 成功：无遮罩，右上角只剩删除
 */
@Composable
fun AttachmentStrip(
    attachments: List<ChatAttachment>,
    onRemove: (String) -> Unit,
    onRetry: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (attachments.isEmpty()) return
    val colors = GlasmioTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        attachments.forEach { attachment ->
            AttachmentThumb(
                attachment = attachment,
                onRemove = { onRemove(attachment.id) },
                onRetry = { onRetry(attachment.id) },
            )
        }
    }
}

@Composable
private fun AttachmentThumb(
    attachment: ChatAttachment,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
) {
    val failed = attachment.state == AttachmentState.Failed
    Box(modifier = Modifier.size(ThumbSize)) {
        AsyncImage(
            // 相册图用本地 uri；图片表情没有本地文件，直接用线上地址。
            model = attachment.uri ?: attachment.url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .then(if (failed) Modifier.clickable(onClick = onRetry) else Modifier),
        )

        when (attachment.state) {
            AttachmentState.Preparing, AttachmentState.Uploading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }
            AttachmentState.Failed -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "重试",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }
            AttachmentState.Ready -> Unit
        }

        // 删除：右上角一颗小圆点。始终可点——传一半反悔也是常见操作。
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            SfIcon(
                systemName = "xmark",
                contentDescription = "移除这张图",
                size = 10.dp,
                tint = androidx.compose.ui.graphics.Color.White,
            )
        }
    }
}

/** 缩略图边长。一行放 4 个多一点，暗示可以横滑。 */
private val ThumbSize = 64.dp
