package io.github.sammynashed.emran.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.sammynashed.emran.data.LocationPreset
import io.github.sammynashed.emran.data.LocationPresets
import io.github.sammynashed.emran.ui.design.ChoiceDialog
import io.github.sammynashed.emran.ui.design.GlassDivider
import io.github.sammynashed.emran.ui.design.GlassSegmented
import io.github.sammynashed.emran.service.AdhanPolicy
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.SkyHost
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.design.dialogPanelColor
import io.github.sammynashed.emran.ui.localization.Text
import io.github.sammynashed.emran.ui.theme.InterFontFamily
import io.github.sammynashed.emran.ui.viewmodel.PrayerViewModel

private const val STEPS = 4

private val METHODS = listOf(
    Triple("EGYPTIAN", "Egyptian General Authority", "الهيئة العامة المصرية للمساحة"),
    Triple("UMM_AL_QURA", "Umm Al-Qura (Mecca)", "جامعة أم القرى (مكة)"),
    Triple("MWL", "Muslim World League", "رابطة العالم الإسلامي"),
    Triple("ISNA", "Islamic Society of North America", "الجمعية الإسلامية لأمريكا الشمالية"),
    Triple("KARACHI", "University of Islamic Sciences, Karachi", "جامعة العلوم الإسلامية، كراتشي"),
)
private val SCHOOLS = listOf(
    Triple("SHAFII", "Standard (Shafi'i, Maliki, Hanbali)", "القياسي (الشافعي، المالكي، الحنبلي)"),
    Triple("HANAFI", "Hanafi", "الحنفي"),
)
private class AdhanChoice(val key: String, val en: String, val ar: String)
private val ADHAN_CHOICES = listOf(
    AdhanChoice("default", "Phone's default sound", "صوت الهاتف الافتراضي"),
    AdhanChoice("ahmad_alnafees", "Ahmad Alnafys", "أحمد النفيس"),
    AdhanChoice("mishary_alafasy", "Mishary Alafasy", "مشاري العفاسي"),
    AdhanChoice("saad_alghamdi", "Saad Alghamdy", "سعد الغامدي"),
)

/**
 * First run: four calm steps on the same sky and glass as the rest of the app.
 *   1. Welcome, and the language.
 *   2. Where you are (your location or a city), which is all the prayer times need.
 *   3. Reminders: allow notifications, choose the adhan.
 *   4. A short review (the two calculation choices live here, with sensible defaults), then in.
 */
@Composable
fun OnboardingScreen(
    viewModel: PrayerViewModel,
    currentLanguage: String = "en",
    onLanguageSelect: (String) -> Unit = {},
    onFinished: (themePreset: String, location: LocationPreset, notificationsEnabled: Boolean, calculationMethod: String, asrSchool: String, defaultAdhanSound: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ar = currentLanguage == "ar"
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var step by remember { mutableStateOf(0) }
    var location by remember { mutableStateOf<LocationPreset?>(null) }
    var method by remember { mutableStateOf("MWL") }
    var school by remember { mutableStateOf("SHAFII") }
    var sound by remember { mutableStateOf("default") }
    // How the adhan should behave: follow the phone (default), a quiet day, or wake me for Fajr.
    var behavior by remember { mutableStateOf("phone") }
    var notifications by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        notifications = ok
        asked = true
    }

    BackHandler(enabled = step > 0) { step -= 1 }

    // Setup is one day in the valley: it begins at sunrise and each answer moves the sun on, until it is night and done.
    val minute = floatArrayOf(405f, 570f, 1035f, 1210f)[step]
    val Scenes = io.github.sammynashed.emran.ui.design.ValleyScene.Companion
    SkyHost(viewModel = viewModel, modifier = modifier, scene = if (step == 0 || step == STEPS - 1) Scenes.Today else Scenes.Setup, minute = minute) {
        val sky = LocalSky.current
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = Space.screen),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val fwd = targetState > initialState
                        (slideInHorizontally(tween(320)) { if (fwd) it / 4 else -it / 4 } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(220)) { if (fwd) -it / 4 else it / 4 } + fadeOut(tween(160)))
                    },
                    label = "onboarding",
                ) { s ->
                    when (s) {
                        0 -> WelcomeStep(ar, onLanguageSelect)
                        1 -> PlaceStep(ar, location) { location = it }
                        2 -> ReminderStep(ar, notifications, asked, sound, { sound = it }, behavior, { behavior = it })
                        else -> ReviewStep(ar, location, method, school, if (notifications) sound else null, { method = it }, { school = it })
                    }
                }
            }

            // Back, and the one big button.
            Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                val last = step == STEPS - 1
                val needsPlace = step == 1 && location == null
                val toAllow = step == 2 && !notifications && !asked
                BigButton(
                    label = when (step) {
                        0 -> if (ar) "ابدأ" else "Get started"
                        2 -> if (toAllow) (if (ar) "السماح بالإشعارات" else "Allow notifications") else if (ar) "متابعة" else "Continue"
                        STEPS - 1 -> if (ar) "ابدأ باستخدام عِمران" else "Start using Emran"
                        else -> if (ar) "متابعة" else "Continue"
                    },
                    enabled = !needsPlace,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (toAllow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (last) {
                        val loc = location ?: (LocationPresets.list.firstOrNull { it.name.contains("Mecca") } ?: LocationPresets.list[0])
                        // The behaviour preset is plain preferences, read by the alarm receiver.
                        io.github.sammynashed.emran.service.AdhanPolicy.apply {
                            setWakeForFajr(context, behavior == "wake")
                            val quiet = behavior == "quiet"
                            listOf("Dhuhr", "Asr").forEach { setMode(context, it, if (quiet) AdhanPolicy.Mode.VIBRATE else AdhanPolicy.Mode.ADHAN) }
                        }
                        onFinished("EXPRESSIVE", loc, notifications, method, school, sound)
                    } else step += 1
                }
                if (step > 0) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        QuietAction(if (ar) "رجوع" else "Back") { step -= 1 }
                        if (toAllow) QuietAction(if (ar) "ليس الآن" else "Not now") { step += 1 }
                    }
                } else Spacer(Modifier.height(44.dp))
            }
        }
    }
}

// ---- 1. Welcome -------------------------------------------------------------------------------

@Composable
private fun WelcomeStep(ar: Boolean, onLanguage: (String) -> Unit) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val open = io.github.sammynashed.emran.ui.design.LocalOpenSky.current
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(28.dp))
        Text(
            if (ar) "عِمران" else "Emran", color = open.ink, fontSize = cappedSp(if (ar) 64f else 68f, 1.1f), lineHeight = cappedSp(if (ar) 92f else 76f, 1.1f),
            fontWeight = FontWeight.Light, letterSpacing = if (ar) 0.sp else (-2).sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            if (ar) "الصلاة والقرآن والأذكار\nبهدوء، ودون إنترنت" else "Prayer, Quran and dhikr,\nquietly and offline.",
            color = open.ink, fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        Spacer(Modifier.weight(1f))
        listOf("ar" to "العربية", "en" to "English").forEachIndexed { i, (code, name) ->
            val on = (code == "ar") == ar
            if (i > 0) GlassDivider()
            Row(
                Modifier.fillMaxWidth().pressRow({
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onLanguage(code)
                }).heightIn(min = 64.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, color = if (on) sky.ink else sky.inkSoft, fontSize = 22.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
                if (on) Icon(Icons.Default.Check, null, tint = sky.ink, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ---- 2. Place ---------------------------------------------------------------------------------

@Composable
private fun PlaceStep(ar: Boolean, selected: LocationPreset?, onPick: (LocationPreset) -> Unit) {
    val sky = LocalSky.current
    var query by remember { mutableStateOf("") }
    val lang = if (ar) "ar" else "en"
    val shown = remember(query, lang) {
        if (query.isBlank()) LocationPresets.list
        else LocationPresets.list.filter { LocationPresets.getLocalizedName(it.name, lang).contains(query, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        Header(
            // The answer takes the question's place.
            selected?.let { LocationPresets.getLocalizedName(it.name, lang) } ?: if (ar) "أين أنت؟" else "Where are you?",
            if (ar) "لحساب مواقيت الصلاة في مدينتك." else "To work out the prayer times for your city.",
        )
        CurrentLocationButton(lang = lang, onLocationResolved = onPick)
        Spacer(Modifier.height(12.dp))

        Text(
            if (ar) "أو اختر مدينتك" else "Or choose your city",
            color = sky.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, tint = sky.inkSoft, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(if (ar) "ابحث عن مدينة أو دولة" else "Search a city or country", color = sky.inkSoft, fontSize = 16.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = sky.ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(sky.ink), modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        GlassDivider()
        // The list sinks into the ground instead of being cut off above the button.
        Box(
            Modifier.fillMaxWidth().weight(1f).drawWithContent {
                drawContent()
                val edge = 44.dp.toPx()
                drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(sky.ground.copy(alpha = 0f), sky.ground), size.height - edge, size.height),
                    Offset(0f, size.height - edge), Size(size.width, edge),
                )
            },
        ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 44.dp)) {
                items(shown) { p ->
                    val on = selected?.name == p.name
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 50.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(p) }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            LocationPresets.getLocalizedName(p.name, lang),
                            color = if (on) sky.ink else sky.inkSoft, fontSize = 16.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (on) Icon(Icons.Default.Check, null, tint = sky.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ---- 3. Reminders -----------------------------------------------------------------------------

@Composable
private fun ReminderStep(
    ar: Boolean,
    granted: Boolean,
    asked: Boolean,
    sound: String,
    onSound: (String) -> Unit,
    behavior: String,
    onBehavior: (String) -> Unit,
) {
    val sky = LocalSky.current
    val context = LocalContext.current
    var playing by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        playing = null
    }
    DisposableEffect(Unit) { onDispose { stop() } }
    fun preview(key: String) {
        if (playing == key) { stop(); return }
        stop()
        runCatching {
            val p = if (key == "default") {
                MediaPlayer().apply {
                    setDataSource(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    prepare()
                }
            } else {
                val res = context.resources.getIdentifier(key, "raw", context.packageName)
                if (res != 0) MediaPlayer.create(context, res) else null
            }
            if (p != null) {
                p.setOnCompletionListener { stop() }
                player = p; playing = key; p.start()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Header(
            if (ar) "التذكيرات" else "Reminders",
            if (ar) "ينبّهك عِمران عند كل صلاة، دون أن يرسل شيئًا إلى أي مكان." else "Emran tells you at each prayer, and sends nothing anywhere.",
        )
        if (!granted) {
            if (asked) Text(
                if (ar) "لم يُسمح بها. يمكنك تفعيلها لاحقًا من إعدادات الهاتف." else "Not allowed. You can turn them on later in the phone's settings.",
                color = sky.ink, fontSize = 17.sp, lineHeight = 26.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            )
        } else {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(
                if (ar) "اختر صوت الأذان" else "Choose the adhan",
                color = sky.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
            Column(Modifier.fillMaxWidth()) {
                ADHAN_CHOICES.forEach { v ->
                    val on = sound == v.key
                    Column(Modifier.fillMaxWidth().pressRow({ onSound(v.key) })) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (ar) v.ar else v.en, color = if (on) sky.ink else sky.inkSoft, fontSize = 17.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f),
                            )
                            if (on) Icon(Icons.Default.Check, null, tint = sky.ink, modifier = Modifier.size(20.dp))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { preview(v.key) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (playing == v.key) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    if (ar) "استماع" else "Listen", tint = sky.ink, modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (ar) "كيف يصلك الأذان؟" else "How should the adhan reach you?",
                color = sky.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
            val opts = listOf(
                "phone" to (if (ar) "حسب هاتفي" else "My phone"),
                "quiet" to (if (ar) "نهار هادئ" else "Quiet day"),
                "wake" to (if (ar) "أيقظني" else "Wake me"),
            )
            GlassSegmented(
                options = if (ar) opts.reversed() else opts,
                selectedKey = behavior,
                onSelect = onBehavior,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                when (behavior) {
                    "quiet" -> if (ar) "الظهر والعصر اهتزاز فقط، والباقي أذان. يحترم الصامت دائمًا." else "Dhuhr and Asr only vibrate; the rest play the adhan. Silent is always respected."
                    "wake" -> if (ar) "أذان الفجر كاملًا بصوت المنبّه حتى لو كان الهاتف صامتًا. غيّره لاحقًا من الإعدادات." else "Fajr plays in full at alarm volume, even on silent. Change it any time in Settings."
                    else -> if (ar) "يتبع الأذان صوت إشعارات هاتفك ووضع الصامت وعدم الإزعاج." else "The adhan follows your phone's notification volume, silent mode and Do Not Disturb."
                },
                color = sky.inkSoft, fontSize = 14.sp,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp),
            )
            }
        }
    }
}

// ---- 4. Review --------------------------------------------------------------------------------

@Composable
private fun ReviewStep(
    ar: Boolean,
    location: LocationPreset?,
    method: String,
    school: String,
    sound: String?,
    onMethod: (String) -> Unit,
    onSchool: (String) -> Unit,
) {
    val sky = LocalSky.current
    val lang = if (ar) "ar" else "en"
    var dialog by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Header(if (ar) "كل شيء جاهز" else "You're all set", if (ar) "يمكنك تغيير أي شيء لاحقًا من الإعدادات." else "You can change any of this later in Settings.")
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                ReviewRow(if (ar) "المدينة" else "City", location?.let { LocationPresets.getLocalizedName(it.name, lang) } ?: "—", false) {}
                ReviewRow(if (ar) "طريقة الحساب" else "Calculation", METHODS.first { it.first == method }.let { if (ar) it.third else it.second }, true) { dialog = "method" }
                ReviewRow(if (ar) "العصر" else "Asr", SCHOOLS.first { it.first == school }.let { if (ar) it.third else it.second }, true) { dialog = "school" }
                ReviewRow(
                    if (ar) "الأذان" else "Adhan",
                    sound?.let { k -> ADHAN_CHOICES.first { it.key == k }.let { if (ar) it.ar else it.en } } ?: (if (ar) "بدون إشعارات" else "No reminders"),
                    false,
                ) {}
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    when (dialog) {
        "method" -> ChoiceDialog(
            title = if (ar) "طريقة الحساب" else "Calculation method",
            options = METHODS.map { it.first to (if (ar) it.third else it.second) },
            selectedKey = method, onPick = { onMethod(it); dialog = null }, onDismiss = { dialog = null },
        )
        "school" -> ChoiceDialog(
            title = if (ar) "حساب العصر" else "Asr calculation",
            options = SCHOOLS.map { it.first to (if (ar) it.third else it.second) },
            selectedKey = school, onPick = { onSchool(it); dialog = null }, onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun ReviewRow(label: String, value: String, editable: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .then(if (editable) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = sky.inkSoft, fontSize = 14.sp, modifier = Modifier.width(96.dp))
        Text(value, color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (editable) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = sky.inkSoft, modifier = Modifier.size(20.dp))
    }
}

// ---- shared -----------------------------------------------------------------------------------

@Composable
private fun Header(title: String, sub: String) {
    val open = io.github.sammynashed.emran.ui.design.LocalOpenSky.current
    // Tall enough for the question to stay in the sky and whatever follows to start on the ground.
    Column(Modifier.fillMaxWidth().heightIn(min = 216.dp).padding(horizontal = 4.dp).padding(top = 22.dp, bottom = 20.dp)) {
        Text(title, color = open.ink, fontSize = cappedSp(40f, 1.1f), lineHeight = cappedSp(52f, 1.1f), fontWeight = FontWeight.Light, maxLines = 2)
        Text(sub, color = open.ink, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun QuietAction(label: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = LocalSky.current.ink, fontSize = 16.sp) }
}

@Composable
private fun BigButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    Box(
        Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp))
            .background(sky.ink.copy(alpha = if (enabled) 1f else 0.3f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = dialogPanelColor(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}
