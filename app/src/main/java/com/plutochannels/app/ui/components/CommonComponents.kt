package com.plutochannels.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.plutochannels.app.data.DataSourceType
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.ui.theme.PlutoColors
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun StatusBadge(
    text: String,
    dotColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            maxLines = 1
        )
    }
}

@Composable
fun DataSourceBadge(source: DataSourceType, modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    when (source) {
        DataSourceType.LIVE_API -> StatusBadge(
            text = s.liveBadge,
            dotColor = PlutoColors.LiveGreen,
            backgroundColor = PlutoColors.LiveGreenSoft,
            modifier = modifier
        )
        DataSourceType.CACHED_API -> StatusBadge(
            text = s.cachedBadge,
            dotColor = PlutoColors.InfoBlue,
            backgroundColor = PlutoColors.InfoBlueSoft,
            modifier = modifier
        )
        DataSourceType.DEMO_PREVIEW -> StatusBadge(
            text = s.previewBadge,
            dotColor = PlutoColors.WarnAmber,
            backgroundColor = PlutoColors.WarnAmberSoft,
            modifier = modifier
        )
    }
}

private val MonogramPalette = listOf(
    Color(0xFF1F3A52),
    Color(0xFF28423B),
    Color(0xFF423622),
    Color(0xFF3E292B),
    Color(0xFF23384A),
    Color(0xFF333B27)
)

@Composable
fun ChannelLogoTile(
    channel: PlutoChannel,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val bgColor = remember(channel.id) {
        MonogramPalette[abs(channel.id.hashCode()) % MonogramPalette.size]
    }
    val initials = remember(channel.name) {
        channel.name
            .split(" ")
            .filter { it.isNotBlank() && it.lowercase() != "pluto" && it.lowercase() != "tv" }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { channel.name.take(2).uppercase() }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, PlutoColors.Border, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = PlutoColors.TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.31f).sp
        )
        if (channel.safeLogoUrl.isNotBlank()) {
            AsyncImage(
                model = channel.safeLogoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlutoColors.SurfaceElevated)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = PlutoColors.Surface,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    content: @Composable () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, label = "tvFocusScale")
    val borderColor by animateColorAsState(
        if (focused) PlutoColors.Yellow else PlutoColors.Border,
        label = "tvFocusBorder"
    )
    val bg by animateColorAsState(
        if (focused) PlutoColors.SurfaceElevated else containerColor,
        label = "tvFocusBg"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        shape = shape,
        color = bg,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor)
    ) {
        content()
    }
}

@Composable
fun CopyUrlRow(
    url: String,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PlutoColors.Background)
            .border(1.dp, if (copied) PlutoColors.LiveGreen else PlutoColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = url,
            color = PlutoColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (copied) PlutoColors.LiveGreen else PlutoColors.Yellow)
                .clickable {
                    clipboard.setText(AnnotatedString(url))
                    copied = true
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = PlutoColors.OnYellow,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (copied) s.copied else s.copyUrl,
                color = PlutoColors.OnYellow,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PlutoColors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PlutoColors.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}
