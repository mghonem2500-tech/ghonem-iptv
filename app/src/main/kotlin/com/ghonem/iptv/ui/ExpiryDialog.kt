package com.ghonem.iptv.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ghonem.iptv.R
import com.ghonem.iptv.data.Messages
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space

/** This dialog is the one light surface in the app, on purpose. */
private val Paper = Color(0xFFFCF8F0)
private val Ink = Color(0xFF171A1F)
private val InkSoft = Color(0xFF5C6470)
private val Hairline = Color(0xFFE9E0CC)
private val WhatsGreen = Color(0xFF1E9E52)

/**
 * The renewal reminder. Centered, light, and the only thing on screen that is not dark.
 *
 * Both buttons close it: the caller sets a state flag, so the dismissal is what the
 * composition reads next. "حسنا" takes focus as it appears, so the centre key on a TV
 * remote or a phone closes it without hunting for the button.
 */
@Composable
fun ExpiryDialog(daysLeft: Int, expiryDate: String?, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ExpiryCard(daysLeft = daysLeft, expiryDate = expiryDate, onDismiss = onDismiss)
    }
}

/**
 * The card itself, separated from the window so a test can draw it and check what the user
 * will actually see.
 */
private val CardTop = Color(0xFF231A3A)
private val CardBottom = Color(0xFF120C22)
private val Gold = Color(0xFFF5C75A)
private val GoldDeep = Color(0xFFC9A03C)
private val CardInk = Color(0xFFF5F7FA)
private val CardInkSoft = Color(0xFFB4AEC6)

/**
 * A small, designed notice rather than a system alert: dark card, gold and violet, a soft
 * glow behind it, tighter type and the two actions side by side.
 */
@Composable
fun ExpiryCard(daysLeft: Int, expiryDate: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val okFocus = remember { FocusRequester() }
    val expired = daysLeft < 0
    val shape = RoundedCornerShape(Radius.l)
    Box(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth(0.74f)
            .shadow(24.dp, shape, clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Gold.copy(alpha = 0.65f), Palette.Violet.copy(alpha = 0.35f))),
                shape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.l, vertical = Space.l),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .shadow(14.dp, CircleShape, clip = false, ambientColor = Gold, spotColor = Palette.Violet)
                    .background(Brush.linearGradient(listOf(Gold, GoldDeep)), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(Space.s))
            Text(
                text = if (expired) Messages.expiredTitle(context) else Messages.renewTitle(context),
                color = Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (!expired) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = Messages.daysLine(context, daysLeft),
                    color = CardInkSoft,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (!expiryDate.isNullOrBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = expiryDate,
                    color = CardInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                text = Messages.renewHint(context),
                color = CardInkSoft,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .shadow(10.dp, RoundedCornerShape(Radius.s), clip = false, ambientColor = Palette.Violet, spotColor = Palette.Violet)
                        .clip(RoundedCornerShape(Radius.s))
                        .background(Brush.horizontalGradient(listOf(Palette.VioletSoft, Palette.VioletDeep)))
                        .focusRequester(okFocus)
                        .tvClickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(Messages.renewOk(context), color = Color(0xFF12081F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(Radius.s))
                        .background(WhatsGreen.copy(alpha = 0.14f))
                        .border(1.dp, WhatsGreen.copy(alpha = 0.75f), RoundedCornerShape(Radius.s))
                        .tvClickable {
                            openRenewalWhatsApp(context)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        Messages.renewWhatsApp(context),
                        color = Color(0xFF57D98A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { okFocus.requestFocus() }
    }
}

/**
 * Opens the renewal chat. WhatsApp's own scheme first, the wa.me page second, and a plain
 * sentence if the phone can do neither. A missing app must never take the app down.
 */
fun openWhatsApp(context: Context, phone: String, text: String): Boolean {
    val encoded = Uri.encode(text)
    val targets = listOf(
        "whatsapp://send?phone=" + phone + "&text=" + encoded,
        "https://wa.me/" + phone + "?text=" + encoded
    )
    for (target in targets) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return true
        } catch (e: Throwable) {
            // fall through to the next way of opening the chat
        }
    }
    return false
}

fun openRenewalWhatsApp(context: Context) {
    if (openWhatsApp(context, Messages.RENEW_PHONE, Messages.renewalText(context))) return
    try {
        android.widget.Toast.makeText(context, Messages.whatsappMissing(context), android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: Throwable) {
        // a toast needs a looper; nothing else is worth doing here
    }
}
