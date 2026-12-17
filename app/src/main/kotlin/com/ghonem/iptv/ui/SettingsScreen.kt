package com.ghonem.iptv.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghonem.iptv.BuildConfig
import com.ghonem.iptv.data.AppState
import com.ghonem.iptv.data.Servers
import com.ghonem.iptv.ui.theme.Palette
import com.ghonem.iptv.ui.theme.Radius
import com.ghonem.iptv.ui.theme.Space
import com.ghonem.iptv.ui.theme.Type

/**
 * Settings, with only the rows that do something. The language switch, the player options,
 * subtitles and parental control are a later build on purpose: a row that does nothing is
 * worse than a row that is not there.
 */
@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit) {
    val context = LocalContext.current
    var confirmLogout by remember { mutableStateOf(false) }
    // Bumped after each change so the rows show the new value at once.
    var settingsVersion by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(Palette.Bg)) {
        ScreenHeader("الإعدادات", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.l)
        ) {
            SettingsSection("الحساب")
            SettingsRow("المستخدم", state.user ?: "-")
            SettingsRow("حالة الحساب", state.accountStatus() ?: "-")
            SettingsRow("الانتهاء", state.expiryDateText() ?: state.expiryText() ?: "-")
            SettingsRow(
                "السيرفر الحالي",
                Servers.byIndex(state.serverIndex).label,
                action = "تبديل",
                onAction = {
                    val next = (state.serverIndex + 1) % Servers.list.size
                    state.switchServer(next)
                }
            )
            SettingsRow("تجديد الاشتراك", "على واتساب", action = "كلّمنا", onAction = {
                openRenewalWhatsApp(context)
            })

            SettingsSection("التشغيل")
            SettingsRow(
                "أبعاد الصورة",
                when (state.aspect()) {
                    1 -> "ملء الشاشة"
                    2 -> "تكبير"
                    else -> "ملائمة الشاشة"
                },
                action = "تغيير",
                onAction = { state.setAspect((state.aspect() + 1) % 3); settingsVersion++ }
            )
            SettingsRow(
                "صيغة البث",
                if (state.streamFormat() == "m3u8") "M3U8" else "TS",
                action = "تغيير",
                onAction = {
                    state.setStreamFormat(if (state.streamFormat() == "m3u8") "ts" else "m3u8")
                    settingsVersion++
                }
            )
            SettingsRow(
                "حجم البافر",
                when (state.bufferLevel()) {
                    0 -> "صغير"
                    2 -> "كبير"
                    else -> "عادي"
                },
                action = "تغيير",
                onAction = { state.setBufferLevel((state.bufferLevel() + 1) % 3); settingsVersion++ }
            )

            SettingsSection("عام")
            SettingsRow("مسح الكاش", "البوسترات والبيانات المحمّلة", action = "مسح", onAction = {
                state.clearCache()
                Toast.makeText(context, "اتمسح", Toast.LENGTH_SHORT).show()
            })
            SettingsRow("عن التطبيق", "GhonemTv " + BuildConfig.VERSION_NAME)

            SettingsSection("الحساب والخروج")
            SettingsRow("تسجيل الخروج", "هيطلب منك الدخول تاني", action = "خروج", onAction = {
                confirmLogout = true
            })
            Spacer(Modifier.height(Space.xxl))
        }
    }
    if (confirmLogout) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("تسجيل الخروج؟") },
            text = { Text("هترجع لشاشة الدخول.") },
            confirmButton = {
                Text(
                    "خروج",
                    color = Palette.Violet,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .tvClickable { confirmLogout = false; state.logout(); onBack() }
                        .padding(Space.m)
                )
            },
            dismissButton = {
                Text(
                    "إلغاء",
                    color = Palette.TextDim,
                    modifier = Modifier.tvClickable { confirmLogout = false }.padding(Space.m)
                )
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    Spacer(Modifier.height(Space.l))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(3.dp)
                .height(16.dp)
                .background(Palette.Violet, RoundedCornerShape(Radius.s))
        )
        Spacer(Modifier.width(Space.s))
        Text(title, color = Palette.Text, fontSize = Type.body.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(Space.s))
}

@Composable
private fun SettingsRow(
    title: String,
    value: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .clip(RoundedCornerShape(Radius.m))
            .background(Palette.Surface)
            .then(if (onAction != null) Modifier.tvClickable { onAction() } else Modifier)
            .padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Palette.Text, fontSize = Type.label.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(value, color = Palette.TextDim, fontSize = Type.caption.sp)
        }
        if (action != null) {
            Text(action, color = Palette.Violet, fontSize = Type.caption.sp, fontWeight = FontWeight.Bold)
        }
    }
}
