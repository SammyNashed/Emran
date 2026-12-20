package io.github.sammynashed.emran.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.data.HijriAdjust
import io.github.sammynashed.emran.data.HumanTime
import io.github.sammynashed.emran.data.Iqama
import io.github.sammynashed.emran.data.PrayerNames
import io.github.sammynashed.emran.data.PrayerTimeCalculator.PrayerTimes
import io.github.sammynashed.emran.data.RamadanDay
import io.github.sammynashed.emran.data.TimeFormat
import io.github.sammynashed.emran.ui.design.LocalOpenSky
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.design.SkyDebug
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.quietStars
import io.github.sammynashed.emran.ui.localization.LocalAppLanguage
import io.github.sammynashed.emran.ui.localization.Text
import io.github.sammynashed.emran.ui.theme.InterFontFamily
import io.github.sammynashed.emran.ui.viewmodel.PrayerViewModel
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.temporal.ChronoField
import java.util.Locale

/** Text that follows the user's font size only up to [max]: for words in a space that cannot grow. */
@Composable
internal fun cappedSp(base: Float, max: Float = 1.2f): TextUnit {
    val fs = LocalDensity.current.fontScale
    return (base * minOf(fs, max) / fs).sp
}

private val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
private fun PrayerTimes.at(key: String): LocalDateTime = when (key) {
    "Fajr" -> fajr; "Sunrise" -> sunrise; "Dhuhr" -> dhuhr; "Asr" -> asr; "Maghrib" -> maghrib; else -> isha
}

/**
 * Today: one valley, and over it the answer people open the app for. The next prayer and how long until it stand in
 * the open sky; the day's five times lie on the near hill; one ayah rests on the ground. No cards.
 *
 * Tap a time to look at that prayer instead, swipe the times for other days, tap the prayer's name for the full
 * timetable, the city for the location, the date for the calendar.
 */
@Composable
fun HomeScreen(
    viewModel: PrayerViewModel,
    onNavigateToPrayers: () -> Unit,
    onNavigateToLocation: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val ar = lang == "ar"
    val pTimes by viewModel.prayerTimes.collectAsState()
    val countdown by viewModel.countdownState.collectAsState()
    val today by viewModel.currentDate.collectAsState()
    val iqama by viewModel.iqamaMinutes.collectAsState()
    val place by viewModel.locationName.collectAsState()
    val zone by viewModel.zoneId.collectAsState()
    val hijriDate by viewModel.calendarBadgeHijri.collectAsState()

    // "Now" at the prayer location, ticking with the countdown. The design debug hour moves it with the sky.
    val now = remember(countdown.formattedRemaining, zone) {
        SkyDebug.timeOfDay()?.let { LocalDateTime.of(today, it) }
            ?: LocalDateTime.now(io.github.sammynashed.emran.data.PrayerTimeCalculator.safeZone(zone))
    }
    val ayah = rememberDailyAyah(today, english = true)

    var dayOffset by rememberSaveable { mutableIntStateOf(0) }
    var pickedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = if (dayOffset == 0) pTimes else remember(today, dayOffset, pTimes) { viewModel.prayerTimesOn(today.plusDays(dayOffset.toLong())) }
    // The prayer the user tapped, unless it is simply the real next one.
    val picked = pickedKey?.takeIf { shown.at(it) != countdown.nextPrayerAt }
    val tomorrowFajr = remember(today, pTimes) { viewModel.prayerTimesOn(today.plusDays(1)).fajr }
    val ramadan = if (picked == null) RamadanDay.line(now, pTimes.fajr, pTimes.maghrib, tomorrowFajr) else null

    BoxWithConstraints(modifier.fillMaxSize()) {
        SupportNudgeHost()
        // The times lie where the near hill is in the painting, whatever the phone's height.
        val density = LocalDensity.current
        val window = with(density) { LocalView.current.height.toDp() }.takeIf { it > 0.dp } ?: maxHeight
        val top = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val hill = (window * 0.655f - top).coerceAtLeast(200.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().heightIn(min = hill).padding(horizontal = Space.screen)) {
                Column(Modifier.fillMaxWidth().padding(bottom = Space.lg)) {
                    TopLine(
                        place = io.github.sammynashed.emran.data.LocationPresets.getLocalizedName(place, lang).substringBefore('،').substringBefore(',').trim(),
                        date = dateLine(today, hijriDate, ar),
                        onPlace = onNavigateToLocation, onDate = onOpenCalendar,
                    )
                    Spacer(Modifier.height(if (window < 700.dp) 2.dp else 14.dp))
                    Hero(
                        viewModel, pTimes, shown, countdown.nextPrayerName, countdown.nextPrayerAt, iqama, now, ar, picked, ramadan,
                        onOpen = onNavigateToPrayers, onReset = { pickedKey = null; dayOffset = 0 },
                    )
                }
            }
            TimesRow(
                shown, dayOffset, countdown.nextPrayerName, countdown.nextPrayerAt, now, ar, picked,
                onSelect = { k -> pickedKey = if (pickedKey == k) null else k },
                onStep = { dayOffset = (dayOffset + it).coerceIn(-365, 365) },
                onToday = { dayOffset = 0; pickedKey = null },
            )
            Spacer(Modifier.height(if (window < 820.dp) 0.dp else 6.dp))
            AyahOfTheDay(ayah, ar, onOpenAyah, Modifier.padding(horizontal = Space.screen - 8.dp))
            Spacer(Modifier.height(78.dp))
        }
    }
}

/** "11 Rajab" / "11 رجب", or the Gregorian day when that is what the calendar badge is set to. */
private fun dateLine(day: LocalDate, hijri: Boolean, ar: Boolean): String = if (hijri) {
    val h = HijriAdjust.hijri(day)
    val month = h.get(ChronoField.MONTH_OF_YEAR) - 1
    "${h.get(ChronoField.DAY_OF_MONTH)} " + (if (ar) HIJRI_AR else HIJRI_EN)[month]
} else {
    DateTimeFormatter.ofPattern("d MMMM", if (ar) Locale("ar") else Locale.ENGLISH).withDecimalStyle(DecimalStyle.STANDARD).format(day)
}

private val HIJRI_EN = listOf("Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah")
private val HIJRI_AR = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")

@Composable
private fun TopLine(place: String, date: String, onPlace: () -> Unit, onDate: () -> Unit) {
    val ink = LocalOpenSky.current.ink
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for ((text, go) in listOf(place to onPlace, date to onDate)) {
            Box(Modifier.heightIn(min = 48.dp).weight(1f, fill = false).pressRow(go).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text(text, color = ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.quietStars())
            }
        }
    }
}

/** What the hero says about one prayer. */
private class HeroWords(val name: String, val lead: String, val strong: String, val tail: String, val small: String)

@Composable
private fun Hero(
    viewModel: PrayerViewModel, times: PrayerTimes, shown: PrayerTimes, nextName: String, nextAt: LocalDateTime?, iqama: Map<String, Int>,
    now: LocalDateTime, ar: Boolean, picked: String?, ramadan: RamadanDay.Line?, onOpen: () -> Unit, onReset: () -> Unit,
) {
    val sky = LocalOpenSky.current
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    fun clock(t: LocalDateTime) = TimeFormat.full(t, ar)
    fun hours(key: String, adhan: LocalDateTime): String {
        val iq = Iqama.at(key, adhan, iqama)
        return when {
            key == "Sunrise" -> clock(adhan)
            iq == null -> if (ar) "الأذان ${clock(adhan)}" else "Adhan ${clock(adhan)}"
            else -> if (ar) "الأذان ${clock(adhan)}، الإقامة ${clock(iq)}" else "Adhan ${clock(adhan)}, iqama ${clock(iq)}"
        }
    }
    // Between an adhan and its iqama the question is how long until the iqama.
    val live = if (picked != null) null else PRAYERS.firstOrNull { k ->
        val adhan = times.at(k)
        val iq = Iqama.at(k, adhan, iqama)
        iq != null && !now.isBefore(adhan) && now.isBefore(iq)
    }
    val key = picked ?: live ?: nextName.removeSuffix(" (Tomorrow)")
    val words = when {
        picked != null -> {
            val at = shown.at(picked)
            val gap = Duration.between(now, at)
            val name = PrayerNames.name(picked, ar, at.toLocalDate())
            if (!gap.isNegative) HeroWords(name, if (ar) "بعد " else "in ", HumanTime.say(gap, ar), "", hours(picked, at))
            else HeroWords(name, if (ar) "منذ " else "", HumanTime.say(gap.negated(), ar), if (ar) "" else " ago", hours(picked, at))
        }
        live != null -> {
            val at = times.at(live)
            HeroWords(
                PrayerNames.name(live, ar, at.toLocalDate()), if (ar) "الإقامة بعد " else "iqama in ",
                HumanTime.say(Duration.between(now, Iqama.at(live, at, iqama)), ar), "", hours(live, at),
            )
        }
        else -> HeroWords(
            PrayerNames.name(nextName, ar), if (ar) "بعد " else "in ", nextAt?.let { HumanTime.say(Duration.between(now, it), ar) }.orEmpty(), "",
            nextAt?.let { hours(key, it) }.orEmpty(),
        )
    }
    val fajr by viewModel.fahrNotifEnabled.collectAsState()
    val sunrise by viewModel.sunriseNotifEnabled.collectAsState()
    val dhuhr by viewModel.dhuhrNotifEnabled.collectAsState()
    val asr by viewModel.asrNotifEnabled.collectAsState()
    val maghrib by viewModel.maghribNotifEnabled.collectAsState()
    val isha by viewModel.ishaNotifEnabled.collectAsState()
    val bellOn = when (key) { "Fajr" -> fajr; "Sunrise" -> sunrise; "Dhuhr" -> dhuhr; "Asr" -> asr; "Maghrib" -> maghrib; else -> isha }

    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        AnimatedContent(
            targetState = words, contentKey = { it.name },
            transitionSpec = { (fadeIn(tween(260, delayMillis = 60)) + slideInVertically(tween(320, delayMillis = 60)) { it / 10 }) togetherWith fadeOut(tween(110)) },
            label = "hero",
        ) { w ->
            Column(
                Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpen()
                },
            ) {
                Text(
                    w.name, color = sky.ink, fontSize = cappedSp(if (ar) 62f else 68f, 1.1f), lineHeight = cappedSp(if (ar) 84f else 76f, 1.1f), fontWeight = FontWeight.Light,
                    letterSpacing = if (ar) 0.em else (-0.035).em, maxLines = 1, softWrap = false,
                    modifier = Modifier.offset(x = if (rtl) 0.dp else (-3).dp).quietStars(),
                )
                Text(
                    buildAnnotatedString {
                        append(w.lead)
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(w.strong) }
                        append(w.tail)
                    },
                    color = sky.ink, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 4.dp).quietStars(),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(words.small, color = sky.ink.copy(alpha = 0.88f), fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f, fill = false).quietStars())
            // The adhan switch for this prayer, where you are already looking at it.
            Box(Modifier.size(48.dp).pressRow({ viewModel.togglePrayerNotification(key) }, corner = 24.dp), contentAlignment = Alignment.Center) {
                Icon(
                    if (bellOn) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                    if (bellOn) (if (ar) "الأذان مفعّل" else "Adhan on") else (if (ar) "الأذان مغلق" else "Adhan off"),
                    tint = sky.ink.copy(alpha = if (bellOn) 0.88f else 0.6f), modifier = Modifier.size(22.dp),
                )
            }
        }
        if (ramadan != null) RamadanLine(ramadan, ar)
        if (picked != null) {
            Box(Modifier.heightIn(min = 48.dp).offset(x = (-4).dp).pressRow(onReset).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                val next = PrayerNames.name(nextName, ar)
                Text(if (ar) "العودة إلى $next" else "Back to $next", color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Ramadan only: the day of Ramadan and what comes next, iftar or the end of suhoor. */
@Composable
fun RamadanLine(line: RamadanDay.Line, ar: Boolean, modifier: Modifier = Modifier) {
    val t = TimeFormat.full(line.at.toLocalTime(), ar)
    val left = HumanTime.say(line.left, ar)
    val text = if (line.iftar) {
        if (ar) "رمضان ${line.day}، الإفطار $t بعد $left" else "Ramadan ${line.day}, iftar $t, in $left"
    } else {
        if (ar) "رمضان ${line.day}، السحور حتى $t بعد $left" else "Ramadan ${line.day}, suhoor until $t, in $left"
    }
    Text(text, color = LocalOpenSky.current.ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, modifier = modifier.quietStars())
}

/**
 * The day's five prayers on the near hill. A small light hangs over the next one. Swipe for the day before or after;
 * the day's name then stands above the times, and a tap on it comes back.
 */
@Composable
private fun TimesRow(
    times: PrayerTimes, dayOffset: Int, nextName: String, nextAt: LocalDateTime?, now: LocalDateTime, ar: Boolean, picked: String?,
    onSelect: (String) -> Unit, onStep: (Int) -> Unit, onToday: () -> Unit,
) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val next = nextName.removeSuffix(" (Tomorrow)")
    val use24 = TimeFormat.use24
    Column(
        Modifier.fillMaxWidth().pointerInput(rtl) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (kotlin.math.abs(total) > 48.dp.toPx()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        // Content follows the finger: in a right-to-left page the next day is to the left.
                        onStep(if (if (rtl) total > 0 else total < 0) 1 else -1)
                    }
                },
                onHorizontalDrag = { _, dx -> total += dx },
            )
        },
    ) {
        AnimatedContent(
            targetState = dayOffset,
            transitionSpec = {
                val dir = (if (targetState > initialState) 1 else -1) * (if (rtl) -1 else 1)
                (slideInHorizontally(tween(280)) { dir * it / 4 } + fadeIn(tween(220, delayMillis = 40))) togetherWith
                    (slideOutHorizontally(tween(220)) { -dir * it / 4 } + fadeOut(tween(120)))
            },
            label = "day",
        ) { offset ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                if (offset != 0) {
                    val label = when (offset) {
                        1 -> if (ar) "غدًا" else "Tomorrow"
                        -1 -> if (ar) "أمس" else "Yesterday"
                        else -> DateTimeFormatter.ofPattern("EEEE d MMMM", if (ar) Locale("ar") else Locale.ENGLISH).withDecimalStyle(DecimalStyle.STANDARD).format(times.fajr)
                    }
                    Box(Modifier.align(Alignment.CenterHorizontally).heightIn(min = 40.dp).pressRow(onToday).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(label, color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    PRAYERS.forEach { key ->
                        val isNext = offset == 0 && key == next
                        // After Isha the lit prayer is tomorrow's Fajr, so it shows tomorrow's minute.
                        val at = if (isNext && nextAt != null) nextAt else times.at(key)
                        val passed = offset == 0 && !isNext && at.isBefore(now)
                        val on = if (picked != null) key == picked else isNext
                        TimeCell(
                            PrayerNames.name(key, ar, at.toLocalDate()), TimeFormat.clock(at.toLocalTime(), use24), on = on, lit = isNext, dim = passed && !on,
                            modifier = Modifier.weight(1f),
                        ) { onSelect(key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeCell(name: String, time: String, on: Boolean, lit: Boolean, dim: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val sky = LocalSky.current
    val ink = sky.ink.copy(alpha = if (on) 1f else if (dim) 0.68f else 0.9f)
    val light by animateFloatAsState(if (lit) 1f else 0f, tween(400), label = "light")
    Column(
        modifier
            .semantics { selected = on }
            .drawBehind {
                if (light > 0.01f) {
                    val c = Offset(size.width / 2, 12.dp.toPx())
                    drawCircle(Brush.radialGradient(listOf(sky.accent.copy(alpha = 0.55f * light), sky.accent.copy(alpha = 0f)), c, 18.dp.toPx()), 18.dp.toPx(), c)
                    drawCircle(sky.accent.copy(alpha = light), 3.5.dp.toPx(), c)
                }
            }
            .pressRow(onClick)
            .padding(top = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, color = ink, fontSize = cappedSp(14f), fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false)
        Text(
            time, color = ink, fontSize = cappedSp(17f), lineHeight = cappedSp(24f), fontFamily = InterFontFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            style = TextStyle(fontFeatureSettings = "tnum"), bypassNumerals = true, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp),
        )
    }
}
