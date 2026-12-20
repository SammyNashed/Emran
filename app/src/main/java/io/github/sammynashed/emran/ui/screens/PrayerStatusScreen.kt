package io.github.sammynashed.emran.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.sammynashed.emran.data.PrayerNames
import io.github.sammynashed.emran.data.TimeFormat
import io.github.sammynashed.emran.service.PrayerStatus
import io.github.sammynashed.emran.ui.design.GlassDivider
import io.github.sammynashed.emran.ui.design.GlassGroup
import io.github.sammynashed.emran.ui.design.GlassSectionLabel
import io.github.sammynashed.emran.ui.design.GlassSegmented
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.SettingsRow
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.localization.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ImageBitmap
import io.github.sammynashed.emran.service.NotifArt
import io.github.sammynashed.emran.ui.design.Brand

/**
 * Settings > Prayer times in notifications. A switch, then its look: every look is shown as the real notification,
 * painted now from the same code that paints the notification, in today's sky.
 */
@Composable
fun PrayerStatusScreen(lang: String, onBack: () -> Unit) {
    val ar = lang == "ar"
    val sky = LocalSky.current
    val context = LocalContext.current
    var on by remember { mutableStateOf(PrayerStatus.isOn(context)) }
    var look by remember { mutableStateOf(PrayerStatus.look(context)) }
    val snap by produceState<PrayerStatus.Snapshot?>(null) { value = withContext(Dispatchers.IO) { PrayerStatus.snapshot(context) } }

    // Android 13+ asks before any notification is shown.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { on = true; PrayerStatus.setOn(context, true) }
    }
    fun turnOn() {
        val need = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (need) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else { on = true; PrayerStatus.setOn(context, true) }
    }
    val blocked = !NotificationManagerCompat.from(context).areNotificationsEnabled()

    // Every look as the very views the notification will carry, built off the main thread for today's sky.
    val previews by produceState<Map<NotifArt.Look, Pair<android.widget.RemoteViews, Boolean>>>(emptyMap(), snap, sky.top, sky.ground) {
        val s = snap ?: return@produceState
        val out = LinkedHashMap<NotifArt.Look, Pair<android.widget.RemoteViews, Boolean>>()
        for (l in NotifArt.Look.values()) {
            val v = withContext(Dispatchers.Default) {
                runCatching { PrayerStatus.views(context, l, s, sky, ar, dark = true).let { (small, big, ticks) -> (big ?: small) to ticks } }.getOrNull()
            } ?: continue
            out[l] = v
            value = LinkedHashMap(out)
        }
    }
    // The header's own countdown, for the looks that tick there.
    val left by produceState(0L, snap) {
        val s = snap ?: return@produceState
        while (true) { value = (s.times[s.next] - System.currentTimeMillis()).coerceAtLeast(0) / 1000; kotlinx.coroutines.delay(1000) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = if (ar) "المواقيت في الإشعارات" else "Prayer times in notifications",
                subtitle = if (ar) "إشعار هادئ يبقى في شريط الإشعارات، سماؤه سماء الوادي في هذه الساعة"
                else "A quiet notification that stays in your panel, with the valley's sky at this hour",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = Space.screen),
            )
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.screen).padding(bottom = 120.dp),
            ) {
                GlassGroup {
                    SettingsRow(
                        icon = Icons.Default.Notifications, minHeight = 50.dp,
                        title = if (ar) "إظهار في الإشعارات" else "Show in notifications",
                        value = if (on) (if (ar) "مفعّل" else "On") else (if (ar) "متوقف" else "Off"),
                        onClick = { if (on) { on = false; PrayerStatus.setOn(context, false) } else turnOn() },
                    )
                }
                if (blocked && on) Text(
                    if (ar) "الإشعارات متوقفة لعِمران في إعدادات هاتفك، فلن يظهر حتى تسمح بها."
                    else "Notifications are turned off for Emran in your phone's settings, so it will not show until you allow them.",
                    color = sky.inkSoft, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(6.dp),
                )
                GlassSectionLabel(if (ar) "الشكل" else "Look")
                Spacer(Modifier.height(4.dp))
                NotifArt.Look.values().forEach { l ->
                    LookCard(
                        look = l, ar = ar, picked = l == look, views = previews[l],
                        header = if (previews[l]?.second == false) (if (ar) "عِمران · " else "Emran · ") + countdown(left) else if (ar) "عِمران · الآن" else "Emran · now",
                        onPick = { look = l; PrayerStatus.setLook(context, l) },
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

private fun countdown(sec: Long) = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)

/** One look as the notification itself: the panel's own grey, its small header, and the notification's real view. */
@Composable
private fun LookCard(look: NotifArt.Look, ar: Boolean, picked: Boolean, views: Pair<android.widget.RemoteViews, Boolean>?, header: String, onPick: () -> Unit) {
    val sky = LocalSky.current
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape).clickable(onClick = onPick)) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Color(0xFF2B2930))
                .border(if (picked) 2.dp else 1.dp, if (picked) Brand.lampOrange else Color.White.copy(alpha = .06f), shape)
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
        ) {
            Text(header, color = Color(0xFFC9C5CF), fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            val h = if (look == NotifArt.Look.STRIP) 46.dp else 110.dp
            if (views != null) androidx.compose.ui.viewinterop.AndroidView(
                factory = { android.widget.FrameLayout(it) },
                update = { fl -> fl.removeAllViews(); fl.addView(views.first.apply(fl.context, fl)) },
                modifier = Modifier.fillMaxWidth().height(h),
            )
            else Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .04f)))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (ar) look.ar else look.en, color = if (picked) Brand.lampOrange else sky.ink,
                fontSize = 16.sp, fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Medium, modifier = Modifier.weight(1f),
            )
            if (picked) Box(Modifier.size(10.dp).clip(CircleShape).background(Brand.lampOrange))
        }
    }
}
