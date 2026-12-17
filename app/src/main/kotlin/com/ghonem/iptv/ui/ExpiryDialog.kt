package com.ghonem.iptv.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
@Composable
fun ExpiryCard(daysLeft: Int, expiryDate: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val okFocus = remember { FocusRequester() }
    val expired = daysLeft < 0
    Column(
        modifier = Modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth(0.88f)
            .background(Paper, RoundedCornerShape(Radius.xl))
            .padding(horizontal = Space.xl, vertical = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(
                    Brush.linearGradient(listOf(Palette.Gold, Palette.GoldDeep)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (expired) "!" else "⏳",
                color = Color.White,
                fontSize = if (expired) 26.sp else 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(Space.l))
        Text(
            text = if (expired) Messages.EXPIRED_TITLE else Messages.RENEW_TITLE,
            color = Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (!expired) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = Messages.daysLine(daysLeft),
                color = InkSoft,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )
        }
        if (!expiryDate.isNullOrBlank()) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = expiryDate,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(Space.s))
        Text(
            text = Messages.RENEW_HINT,
            color = InkSoft,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Space.l))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Hairline)
        )
        Spacer(Modifier.height(Space.l))
        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .focusRequester(okFocus),
            shape = RoundedCornerShape(Radius.m),
            colors = ButtonDefaults.buttonColors(
                containerColor = Palette.Gold,
                contentColor = Color(0xFF1A1408)
            )
        ) {
            Text(Messages.RENEW_OK, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(Space.s))
        OutlinedButton(
            onClick = {
                openWhatsApp(context)
                onDismiss()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(Radius.m),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsGreen),
            border = BorderStroke(1.dp, WhatsGreen)
        ) {
            Text(Messages.RENEW_WHATSAPP, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    LaunchedEffect(Unit) {
        runCatching { okFocus.requestFocus() }
    }
}

/**
 * Opens the renewal chat. WhatsApp's own scheme first, the wa.me page second, and a plain
 * sentence if the phone can do neither. A missing app must never take the app down.
 */
private fun openWhatsApp(context: Context) {
    val text = Uri.encode(Messages.RENEW_WHATSAPP_TEXT)
    val targets = listOf(
        "whatsapp://send?phone=" + Messages.RENEW_PHONE + "&text=" + text,
        "https://wa.me/" + Messages.RENEW_PHONE + "?text=" + text
    )
    for (target in targets) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (e: Throwable) {
            // fall through to the next way of opening the chat
        }
    }
    try {
        android.widget.Toast.makeText(context, Messages.WHATSAPP_MISSING, android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: Throwable) {
        // a toast needs a looper; nothing else is worth doing here
    }
}
