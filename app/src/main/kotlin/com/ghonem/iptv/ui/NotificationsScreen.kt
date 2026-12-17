package com.ghonem.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Messages
import com.ghonem.iptv.data.Notice
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * What the bell opens: the update, the subscription, and anything the owner pushed from his
 * own feed. Reading it clears the dot.
 */
@Composable
fun NotificationsScreen(
    state: AppState,
    updateVersion: String?,
    onDownloadUpdate: () -> Unit,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { state.markNoticesRead() }
    Column(Modifier.fillMaxSize().background(Palette.Bg)) {
        ScreenHeader(stringResource(R.string.notifications), onBack = onBack)
        val notices = ArrayList<Notice>()
        if (updateVersion != null) {
            notices.add(
                Notice(
                    id = "update",
                    title = stringResource(R.string.new_version, updateVersion),
                    body = stringResource(R.string.update_body)
                )
            )
        }
        val days = state.daysLeft()
        if (days != null && days <= 7) {
            notices.add(
                Notice(
                    id = "expiry",
                    title = if (days < 0) Messages.expiredTitle(context) else Messages.renewTitle(context),
                    body = if (days < 0) stringResource(R.string.expired_body)
                    else Messages.daysLine(context, days) + context.getString(R.string.renew_suffix)
                )
            )
        }
        notices.addAll(state.feedNotices)
        if (notices.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_notifications), color = Palette.TextDim, fontSize = Type.body.sp)
            }
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Space.l)
        ) {
            items(notices, key = { it.id }) { notice ->
                NoticeCard(
                    notice = notice,
                    action = when (notice.id) {
                        "update" -> stringResource(R.string.download_update) to onDownloadUpdate
                        "expiry" -> stringResource(R.string.renew_whatsapp) to { openRenewalWhatsApp(context) }
                        else -> if (notice.url != null) stringResource(R.string.open) to { state.openNotice(notice.url) } else null to {}
                    }
                )
                Spacer(Modifier.height(Space.m))
            }
        }
    }
}

@Composable
private fun NoticeCard(notice: Notice, action: Pair<String?, () -> Unit>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.l))
            .background(Palette.Surface)
            .padding(Space.l)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(Palette.Violet, CircleShape)
            )
            Spacer(Modifier.width(Space.s))
            Text(
                notice.title,
                color = Palette.Text,
                fontSize = Type.body.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (notice.body.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                notice.body,
                color = Palette.TextDim,
                fontSize = Type.label.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        val label = action.first
        if (label != null) {
            Spacer(Modifier.height(Space.m))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Palette.Violet)
                    .tvClickable { action.second() }
                    .padding(horizontal = Space.l, vertical = Space.s)
            ) {
                Text(label, color = Color(0xFF12081F), fontSize = Type.label.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
