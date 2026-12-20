package io.github.sammynashed.emran.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Icon
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import io.github.sammynashed.emran.LocalDockVisible
import io.github.sammynashed.emran.ui.design.GlassButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.R
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.quietStars
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.localization.LocalAppLanguage
import io.github.sammynashed.emran.ui.localization.Text
import io.github.sammynashed.emran.ui.viewmodel.PrayerViewModel
import kotlin.math.abs

/**
 * Qibla, for someone about to pray: one question, which way do I face?
 *
 * The prayer mat turns live toward the Kaaba. Turn until the Kaaba reaches the mark at the
 * top and the mat stands straight; the phone buzzes once and says so. Everything that makes
 * this accurate (true north, smoothing, interference) happens out of sight in
 * [rememberQiblaReading]; the user only ever sees one line of guidance.
 */
@Composable
fun QiblaCompassScreen(
    viewModel: PrayerViewModel,
    modifier: Modifier = Modifier,
) {
    val ar = LocalAppLanguage.current == "ar"
    val sky = LocalSky.current
    val context = LocalContext.current
    val lat by viewModel.latitude.collectAsState()
    val lon by viewModel.longitude.collectAsState()
    val q = rememberQiblaReading(lat, lon)

    fun hasCamera() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    // The compass first, always: the camera view is one tap away, explained in words before the system asks.
    var wantRoom by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        wantRoom = ok
        refused = !ok
    }
    val roomView = wantRoom && hasCamera()

    // The room view is full screen; the dock steps aside while it is up.
    val dock = LocalDockVisible.current
    DisposableEffect(roomView) {
        dock.value = !roomView
        onDispose { dock.value = true }
    }

    LaunchedEffect(q.facing) {
        if (q.facing) {
            qiblaBuzz(context)
        }
    }

    if (roomView) {
        androidx.activity.compose.BackHandler { wantRoom = false }
        Box(modifier.fillMaxSize().background(Color.Black)) {
            CameraFeed(Modifier.fillMaxSize())
            QiblaArOverlay(q)
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RoundCamButton(Icons.AutoMirrored.Filled.ArrowBack, if (ar) "البوصلة" else "Compass") { wantRoom = false }
            }
            val (line, sub) = if (q.ready && !q.upright) {
                (if (ar) "أمسك الهاتف بشكل عمودي" else "Hold the phone upright") to null
            } else qiblaHint(q, ar).let { (l, extra) -> listOfNotNull(l.first, l.second).joinToString(" ") to extra }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 40.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(26.dp)).background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text(line, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                if (sub != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(sub, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
        }
        return
    }

    val open = io.github.sammynashed.emran.ui.design.LocalOpenSky.current
    val land = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val up = if (land) sky else open
    val (line, sub) = qiblaHint(q, ar)
    val bearing = remember(lat, lon) { (io.github.sammynashed.emran.ui.screens.qiblaBearing(lat, lon) + 0.5f).toInt() % 360 }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.screen + 4.dp).padding(top = if (land) 4.dp else 36.dp)) {
            Text(
                if (ar) "القبلة" else "Qibla", color = up.ink, fontSize = cappedSp(if (ar) 50f else 54f, 1.1f), lineHeight = cappedSp(if (ar) 72f else 62f, 1.1f),
                fontWeight = FontWeight.Light, letterSpacing = if (ar) 0.sp else (-1.6).sp, maxLines = 1, modifier = Modifier.quietStars(),
            )
            AnimatedContent(targetState = line to sub, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, contentKey = { it.first.first }, label = "hint") { (l, extra) ->
                Column {
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(l.first)
                            if (l.second != null) { append(" "); pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Medium)); append(l.second!!); pop() }
                        },
                        color = up.ink, fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Light, modifier = Modifier.quietStars(),
                    )
                    if (extra != null) Text(extra, color = up.inkSoft, fontSize = 16.sp, modifier = Modifier.quietStars())
                }
            }
        }
        // The dial: a wide arc of the horizon, wider than the screen, with the Qibla as a light on it.
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.BottomCenter) {
            QiblaArc(q, bearing, Modifier.fillMaxSize())
            Column(Modifier.padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$bearing°", color = sky.ink, fontSize = cappedSp(50f, 1.1f), lineHeight = cappedSp(58f, 1.1f), fontWeight = FontWeight.Light, bypassNumerals = true)
                Text(if (ar) "من الشمال" else "from north", color = sky.inkSoft, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.pressRow({ if (hasCamera()) wantRoom = true else ask.launch(Manifest.permission.CAMERA) }, corner = 27.dp)
                        .background(sky.ink.copy(alpha = 0.10f)).heightIn(min = 54.dp).padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = sky.ink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(if (ar) "اعرض القبلة في غرفتك" else "Show the Qibla in your room", color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                if (refused) Text(
                    if (ar) "الكاميرا غير مسموحة. يمكنك السماح بها من إعدادات الهاتف." else "Camera access is off. You can allow it in the phone's settings.",
                    color = sky.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp, start = 24.dp, end = 24.dp),
                )
            }
        }
        Spacer(Modifier.height(if (land) 12.dp else 104.dp))
    }
}

/**
 * The compass as a horizon: short marks every three degrees, a longer one every thirty, turning with the phone. The
 * bright mark at the top is straight ahead; the light is the Qibla. When they meet, the light opens into a ring.
 */
@Composable
private fun QiblaArc(q: QiblaReading, bearing: Int, modifier: Modifier) {
    val sky = LocalSky.current
    val angle = rememberMatAngle(q.turn)
    val lit by animateFloatAsState(if (q.facing) 1f else 0f, tween(320), label = "lit")
    val window = androidx.compose.ui.platform.LocalView.current
    val ground = remember { mutableFloatStateOf(0f) }
    val y = remember { mutableFloatStateOf(0f) }
    // One ring of light travels out the moment the phone lines up.
    val ring = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(q.facing) { if (q.facing) { ring.snapTo(0f); ring.animateTo(1f, tween(1100)) } }
    Canvas(modifier.onGloballyPositioned { y.floatValue = it.positionInRoot().y; ground.floatValue = window.height * 0.545f }) {
        val r = minOf(size.width * 0.62f, size.height * 0.86f)
        // Below the hills, on the ground, with room for the number inside it.
        val c = Offset(size.width / 2, r + maxOf(34.dp.toPx(), minOf(ground.floatValue - y.floatValue, size.height - 250.dp.toPx())))
        val turn = if (q.ready) angle else 0f
        for (i in 0 until 120) {
            val deg = i * 3f + turn - bearing // the long marks count from north
            val near = kotlin.math.cos(Math.toRadians(deg.toDouble())).toFloat()
            if (near < -0.35f) continue
            val long = i % 10 == 0
            val rad = Math.toRadians(deg.toDouble())
            val dir = Offset(kotlin.math.sin(rad).toFloat(), -kotlin.math.cos(rad).toFloat())
            val len = (if (long) 18.dp else 10.dp).toPx()
            drawLine(androidx.compose.ui.graphics.lerp(sky.ink, sky.accent, lit).copy(alpha = ((if (long) 0.85f else 0.38f) + 0.15f * lit) * ((near + 0.35f) / 0.6f).coerceIn(0f, 1f)), c + dir * (r - len), c + dir * r, 1.4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        // Straight ahead.
        drawLine(sky.ink, Offset(c.x, c.y - r - 18.dp.toPx()), Offset(c.x, c.y - r - 6.dp.toPx()), 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        if (ring.value < 1f) drawCircle(sky.accent.copy(alpha = 0.7f * (1f - ring.value)), (14 + 150 * ring.value).dp.toPx(), Offset(c.x, c.y - r), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        if (q.ready) {
            val rad = Math.toRadians(turn.toDouble())
            val at = c + Offset(kotlin.math.sin(rad).toFloat(), -kotlin.math.cos(rad).toFloat()) * r
            val halo = (26 + 26 * lit).dp.toPx()
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(sky.accent.copy(alpha = 0.42f + 0.3f * lit), sky.accent.copy(alpha = 0f)), at, halo), halo, at)
            drawCircle(sky.accent, (10 + 6 * lit).dp.toPx(), at)
        }
    }
}

@Composable
private fun RoundCamButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Two firm pulses: felt in the hand even when the phone's touch vibration is turned off. */
private fun qiblaBuzz(context: android.content.Context) {
    @Suppress("DEPRECATION")
    val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator ?: return
    runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 70, 90, 160), intArrayOf(0, 190, 0, 255), -1))
        else @Suppress("DEPRECATION") v.vibrate(longArrayOf(0, 70, 90, 160), -1)
    }
}

/** The one line a user reads, with its degrees apart, and (rarely) a quieter second line. */
fun qiblaHint(q: QiblaReading, ar: Boolean): Pair<Pair<String, String?>, String?> = when {
    !q.ready -> ((if (ar) "جارٍ تحديد الاتجاه…" else "Finding the direction…") to null) to null
    // The direction always shows; when the compass is disturbed the line under it says so.
    else -> when {
        q.facing -> (if (ar) "أنت باتجاه القبلة" else "You're facing the Qibla") to null
        q.turn > 0 -> (if (ar) "دُر يميناً" else "Turn right") to "${abs(q.turn).toInt()}°"
        else -> (if (ar) "دُر يساراً" else "Turn left") to "${abs(q.turn).toInt()}°"
    } to if (q.calibrate) (if (ar) "البوصلة غير دقيقة الآن: حرّك الهاتف على شكل 8" else "Compass is unsure: move the phone in a figure 8") else null
}

/**
 * The turn as one continuous angle, so crossing ±180° keeps going the short way instead of
 * spinning the mat all the way round.
 */
@Composable
fun rememberMatAngle(turn: Float): Float {
    var unwrapped by remember { mutableFloatStateOf(turn) }
    var last by remember { mutableFloatStateOf(turn) }
    var d = turn - last
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    if (d != 0f) {
        unwrapped += d
        last = turn
    }
    return unwrapped
}

/** A flat little Kaaba: a black block with the gold band of the kiswa, on a thin halo. */
fun DrawScope.drawKaaba(at: Offset, s: Float, halo: Color) {
    drawCircle(halo.copy(alpha = 0.22f), s * 0.95f, at)
    val tl = Offset(at.x - s / 2, at.y - s / 2)
    drawRoundRect(Color(0xFF15161A), tl, Size(s, s), CornerRadius(s * 0.12f))
    drawRect(Color(0xFFD4AF5A), Offset(tl.x, tl.y + s * 0.26f), Size(s, s * 0.12f))
    drawRect(Color(0xFFD4AF5A), Offset(tl.x + s * 0.60f, tl.y + s * 0.50f), Size(s * 0.18f, s * 0.36f))
}

