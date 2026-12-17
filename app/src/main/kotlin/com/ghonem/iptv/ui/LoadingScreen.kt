package com.ghonem.iptv.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.R
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.SectionState
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * The launch screen. It exists so the home screen is already full when he lands on it:
 * the three sections download here, each showing its own state, and the app moves on as
 * soon as they are all settled. No counts, no host, no error codes.
 */
@Composable
fun LoadingScreen(state: AppState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Palette.Bg, Color(0xFF120C22), Palette.Bg)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = Space.xl)
        ) {
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = null,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(Radius.l))
            )
            Spacer(Modifier.height(Space.m))
            Text(
                "GhonemTv",
                color = Palette.Text,
                fontSize = Type.title.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                stringResource(R.string.loading_preparing_content),
                color = Palette.TextFaint,
                fontSize = Type.caption.sp
            )
            Spacer(Modifier.height(Space.xxl))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                SectionTile(stringResource(R.string.loading_movies), state.vodSection)
                SectionTile(stringResource(R.string.loading_series), state.seriesSection)
                SectionTile(stringResource(R.string.loading_live), state.liveSection)
            }
            Spacer(Modifier.height(Space.xxl))
            PulsingDots()
        }
    }
}

@Composable
private fun SectionTile(title: String, section: SectionState) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.SurfaceHigh)
            .padding(vertical = Space.m, horizontal = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            color = Palette.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Space.s))
        when (section) {
            SectionState.DONE -> Text(stringResource(R.string.state_done), color = Palette.Success, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            SectionState.FAILED -> Text(stringResource(R.string.state_failed), color = Palette.Danger, fontSize = 12.sp)
            SectionState.LOADING -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = Palette.Violet,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.height(Space.xs))
                Text(stringResource(R.string.state_loading), color = Palette.TextDim, fontSize = 11.sp)
            }
            SectionState.IDLE -> Text(stringResource(R.string.state_waiting), color = Palette.TextFaint, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PulsingDots() {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        for (index in 0 until 3) {
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700, delayMillis = index * 180),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot" + index
            )
            Box(
                Modifier
                    .size(9.dp)
                    .alpha(alpha)
                    .background(Palette.Violet, CircleShape)
            )
        }
    }
}
