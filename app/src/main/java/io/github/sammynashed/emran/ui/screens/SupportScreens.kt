package io.github.sammynashed.emran.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.data.SupportNudge
import io.github.sammynashed.emran.ui.design.GlassDialog
import io.github.sammynashed.emran.ui.design.GlassDivider
import io.github.sammynashed.emran.ui.design.GlassGroup
import io.github.sammynashed.emran.ui.design.GlassSegmented
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.SettingsRow
import io.github.sammynashed.emran.ui.localization.LocalAppLanguage

/** Same sentence the website says. Free, and it stays free. */
fun supportLead(ar: Boolean): String =
    if (ar) "عِمران مجاني وسيبقى كذلك. إن نفعك وأحببت أن تعين على استمراره، فهذه طرق الدعم."
    else "Emran is free and will stay free. If it helped you and you'd like to keep it going, here's how."

private fun openKofi(context: Context) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportNudge.KOFI)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun copySham(context: Context, ar: Boolean) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ShamCash", SupportNudge.SHAM))
    Toast.makeText(context, if (ar) "تم نسخ العنوان" else "Address copied", Toast.LENGTH_SHORT).show()
}

/** The two ways to support: Ko-fi (card or PayPal, anywhere) and ShamCash (people in Syria). Used by the page and the reminder. */
@Composable
fun SupportOptionsGroup(ar: Boolean) {
    val context = LocalContext.current
    GlassGroup {
        SettingsRow(
            icon = Icons.Outlined.CreditCard, minHeight = 50.dp,
            title = "Ko-fi",
            value = if (ar) "بالبطاقة أو PayPal" else "Card or PayPal",
            onClick = { openKofi(context) },
        )
        GlassDivider()
        SettingsRow(
            icon = Icons.Outlined.AccountBalanceWallet, minHeight = 50.dp,
            title = if (ar) "شام كاش (سوريا)" else "ShamCash (Syria)",
            value = if (ar) "انسخ العنوان" else "Copy address",
            onClick = { copySham(context, ar) },
        )
    }
}

/** Settings > Help & about > Support Emran. */
@Composable
fun SupportPageContent() {
    val ar = LocalAppLanguage.current == "ar"
    val context = LocalContext.current
    val sky = LocalSky.current
    var remind by remember { mutableStateOf(SupportNudge.enabled(context)) }
    Text(supportLead(ar), color = sky.inkSoft, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    Spacer(Modifier.height(16.dp))
    SupportOptionsGroup(ar)
    Spacer(Modifier.height(16.dp))
    GlassGroup {
        SettingsRow(
            icon = Icons.Outlined.NotificationsNone, minHeight = 50.dp,
            title = if (ar) "تذكير هادئ" else "A quiet reminder",
            onClick = null,
            trailing = {
                GlassSegmented(
                    // The control lays out left to right; in Arabic the first choice belongs on the right.
                    options = listOf("on" to (if (ar) "مفعّل" else "On"), "off" to (if (ar) "متوقف" else "Off")).let { if (ar) it.reversed() else it },
                    selectedKey = if (remind) "on" else "off",
                    onSelect = { remind = it == "on"; SupportNudge.setEnabled(context, remind) },
                    modifier = Modifier.width(if (ar) 150.dp else 132.dp),
                )
            },
        )
    }
}

/**
 * Home hosts this. Once, after three weeks of use (and at most once more 60 days later), a dismissible card says Emran is free
 * and how to support it. "Not now" closes it; "Don't remind me again" switches the reminder off for good.
 */
@Composable
fun SupportNudgeHost() {
    val context = LocalContext.current
    val ar = LocalAppLanguage.current == "ar"
    var show by remember { mutableStateOf(SupportNudge.due(context)) }
    if (!show) return
    LaunchedEffect(Unit) { SupportNudge.markShown(context) }
    GlassDialog(
        onDismiss = { show = false },
        title = if (ar) "ادعم عِمران" else "Support Emran",
        dismissLabel = if (ar) "ليس الآن" else "Not now",
    ) {
        Text(supportLead(ar), color = LocalSky.current.inkSoft, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(14.dp))
        SupportOptionsGroup(ar)
        Spacer(Modifier.height(10.dp))
        GlassGroup {
            SettingsRow(
                icon = Icons.Outlined.NotificationsNone, minHeight = 46.dp, chevron = false,
                title = if (ar) "لا تذكّرني مرة أخرى" else "Don't remind me again",
                onClick = { SupportNudge.setEnabled(context, false); show = false },
            )
        }
    }
}
