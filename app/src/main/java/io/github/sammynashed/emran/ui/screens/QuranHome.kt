package io.github.sammynashed.emran.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.data.QuranChapter
import io.github.sammynashed.emran.data.audio.AudioStore
import io.github.sammynashed.emran.data.audio.Reciters
import io.github.sammynashed.emran.data.hadith.Bookmark
import io.github.sammynashed.emran.data.hadith.HadithBookmarks
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.graphics.Color
import io.github.sammynashed.emran.ui.design.GlassPanel
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.quietStars
import io.github.sammynashed.emran.ui.design.Radius
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.localization.Text
import io.github.sammynashed.emran.ui.viewmodel.QuranViewModel

/** Arabic for matching: drops diacritics and Quranic marks, and folds the letter variants people type differently. */
internal fun normalizeArabic(s: String): String = buildString(s.length) {
    for (ch in s) {
        val c = ch.code
        if (c in 0x064B..0x065F || c in 0x0610..0x061A || c in 0x06D6..0x06ED || c == 0x0670 || c == 0x0640 || c in 0x08D3..0x08FF) continue
        append(
            when (ch) {
                'ٱ', 'أ', 'إ', 'آ' -> 'ا'
                'ى', 'ی' -> 'ي'
                'ة' -> 'ه'
                'ک' -> 'ك'
                else -> ch
            }
        )
    }
}

/** Where each of the 30 ajzāʾ begins (surah, ayah); checked against the muṣḥaf's page starts. */
private val JUZ_START = listOf(
    1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
    9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
    29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
)

private class Hit(val surah: Int, val ayah: Int, val text: String, val plain: String)

private var searchIndex: List<Hit> = emptyList()

/**
 * The Quran tab: the surah you stopped in stands over the valley with the way back into it, then the ways in besides
 * reading, then every surah (or juz) straight on the ground. One search field finds surahs by name and ayat by their
 * words or number. Scrolling down tilts the camera until only a strip of hills is left behind the status bar.
 */
@Composable
fun QuranHomePage(
    lang: String,
    chapters: List<QuranChapter>,
    resumeChapter: QuranChapter?,
    khatmah: QuranViewModel.Khatmah?,
    onOpen: (QuranChapter, Int?) -> Unit,
    /** The mushaf page the reader stopped on, or null. */
    resumePage: Int? = null,
    onOpenPlayer: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
    onOpenReciters: () -> Unit = {},
    onMakeVideo: () -> Unit = {},
    onOpenGroupKhatmah: () -> Unit = {},
    /** Per juz 0..1 of my khatmah, and the way into its garden. */
    juzRead: List<Float> = emptyList(),
    onOpenMyKhatmah: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ar = lang == "ar"
    val sky = LocalSky.current
    val open = io.github.sammynashed.emran.ui.design.LocalOpenSky.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var byJuz by rememberSaveable { mutableStateOf(false) }
    val searching = query.isNotBlank()
    androidx.activity.compose.BackHandler(enabled = searching) { query = "" }

    val bookmarks by HadithBookmarks.all.collectAsState()
    LaunchedEffect(Unit) { HadithBookmarks.ensureLoaded(context) }
    val marks = remember(bookmarks) { bookmarks.filterIsInstance<Bookmark.AyahRef>().sortedByDescending { it.savedAt } }

    // Every ayah, stripped for matching, built once in the background for the search.
    val index by produceState(searchIndex, searching) {
        if (searching && searchIndex.isEmpty()) searchIndex = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val repo = io.github.sammynashed.emran.data.repository.QuranRepository(context.applicationContext)
                repo.getChapters().flatMap { ch -> repo.getSurahVerses(ch.id).verses.map { Hit(ch.id, it.id, it.text, normalizeArabic(it.text)) } }
            }.getOrDefault(emptyList())
        }
        value = searchIndex
    }
    val hits = remember(query, index) {
        val q = normalizeArabic(query.trim())
        val ref = Regex("^(\\d{1,3})\\s*[:/.\\s]\\s*(\\d{1,3})$").find(query.trim())
        when {
            ref != null -> index.filter { it.surah == ref.groupValues[1].toInt() && it.ayah == ref.groupValues[2].toInt() }
            q.length >= 2 && q.any { it.code in 0x0600..0x06FF } -> index.filter { it.plain.contains(q) }.take(80)
            else -> emptyList()
        }
    }
    val named = remember(query, chapters) {
        val q = normalizeArabic(query.trim()).lowercase()
        if (q.isEmpty()) chapters else chapters.filter {
            it.id.toString() == q || normalizeArabic(it.name).contains(q) || it.transliteration.lowercase().replace("-", " ").contains(q.replace("-", " "))
        }
    }
    fun go(ch: QuranChapter, ayah: Int?) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpen(ch, ayah) }
    fun chapter(id: Int) = chapters.firstOrNull { it.id == id }

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val far = with(androidx.compose.ui.platform.LocalDensity.current) { 90.dp.roundToPx() }
    val low by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > far } }
    if (low || searching) io.github.sammynashed.emran.ui.design.InnerPage()
    LaunchedEffect(searching) { list.scrollToItem(0) }

    val view = androidx.compose.ui.platform.LocalView.current
    val window = with(androidx.compose.ui.platform.LocalDensity.current) { view.height.toDp() }.takeIf { it > 0.dp } ?: 860.dp
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = 120.dp)) {
            if (!searching) item(key = "hero") {
                val target = resumeChapter ?: chapter(1)
                val ink = if (wide) sky else open
                Column(Modifier.fillMaxWidth().heightIn(min = if (wide) 0.dp else window * 0.455f - 24.dp).padding(horizontal = 4.dp).padding(top = if (wide) 8.dp else 36.dp)) {
                    if (target != null) {
                        Text(
                            if (ar) target.name else target.transliteration,
                            color = ink.ink, fontSize = cappedSp(if (ar) 52f else 54f, 1.1f), lineHeight = cappedSp(if (ar) 76f else 62f, 1.1f),
                            fontWeight = FontWeight.Light, letterSpacing = if (ar) 0.sp else (-1.6).sp, maxLines = 1, softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.quietStars(),
                        )
                        Text(
                            when {
                                resumeChapter == null -> surahMetaLabel(target.type, target.total_verses, lang)
                                resumePage != null -> if (ar) "الصفحة $resumePage من 604" else "Page $resumePage of 604"
                                else -> surahMetaLabel(target.type, target.total_verses, lang)
                            },
                            color = ink.ink, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 2.dp).quietStars(),
                        )
                        Spacer(Modifier.height(18.dp))
                        io.github.sammynashed.emran.ui.design.PrimaryButton(
                            if (resumeChapter != null) (if (ar) "تابع القراءة" else "Continue reading") else (if (ar) "ابدأ القراءة" else "Start reading"),
                            onClick = { onOpen(target, null) },
                        )
                    }
                }
            }
            if (!searching) item(key = "ways") {
                // The ways in besides reading. A dot on Listen while something recites.
                val now by io.github.sammynashed.emran.data.audio.QuranAudio.state.collectAsState()
                val reciting = now?.playing == true
                val ways = listOf(
                    Triple(Icons.Outlined.Headphones, if (ar) "استمع" else "Listen", onOpenPlayer),
                    Triple(Icons.Outlined.GraphicEq, if (ar) "القرّاء" else "Reciters", onOpenReciters),
                    Triple(Icons.Outlined.BookmarkBorder, if (ar) "المحفوظات" else "Saved", onOpenSaved),
                    Triple(Icons.Outlined.LocalFlorist, if (ar) "الختمة" else "Khatmah", onOpenGroupKhatmah),
                    Triple(Icons.Outlined.Movie, if (ar) "فيديو" else "Video", onMakeVideo),
                )
                Column {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        ways.forEachIndexed { i, (icon, label, act) ->
                            Column(Modifier.weight(1f).pressRow(act).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Icon(icon, null, tint = sky.ink, modifier = Modifier.size(25.dp))
                                    if (i == 0 && reciting) Box(Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-3).dp).size(8.dp).background(sky.accent, CircleShape))
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(label, color = sky.ink.copy(alpha = 0.85f), fontSize = cappedSp(13f), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if (khatmah != null && khatmah.pages > 0) KhatmahLine(khatmah, juzRead, ar, onOpenMyKhatmah)
                    // Your marks ("I stopped here"), newest first. All of them are in Saved.
                    if (marks.isNotEmpty()) LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(marks, key = { it.key }) { m ->
                            val ch = chapter(m.surah) ?: return@items
                            GlassPanel(Modifier.clickable { go(ch, m.ayah) }, cornerRadius = 22.dp) {
                                Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Bookmark, null, tint = sky.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (ar) "${ch.name} ${m.ayah}" else "${ch.transliteration} ${m.surah}:${m.ayah}", color = sky.ink, fontSize = 15.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "search") {
                QuranSearchField(query, { query = it }, if (ar) "سورة، أو آية، أو 2:255" else "Surah, ayah or 2:255", Modifier.padding(top = if (searching) 10.dp else 14.dp))
            }
            if (!searching) item(key = "by") {
                Row(Modifier.padding(top = 10.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    listOf(false to (if (ar) "السور" else "Surahs"), true to (if (ar) "الأجزاء" else "Juz")).forEach { (juz, label) ->
                        val on = byJuz == juz
                        Box(Modifier.heightIn(min = 48.dp).pressRow({ byJuz = juz }).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (on) sky.ink else sky.inkSoft, fontSize = 17.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
            if (byJuz && !searching) items(30, key = { "j$it" }) { i ->
                val (s0, a0) = JUZ_START[i]
                val ch = chapter(s0)
                SurahRow(i + 1, if (ar) "الجزء ${i + 1}" else "Juz ${i + 1}", if (ar) "${ch?.name ?: s0} $a0" else "${ch?.transliteration ?: s0} $s0:$a0", false) {
                    if (ch != null) go(ch, if (a0 > 1) a0 else null)
                }
            } else items(if (searching) named.take(if (hits.isEmpty()) 114 else 6) else named, key = { "s${it.id}" }) { ch ->
                SurahRow(ch.id, if (ar) ch.name else ch.transliteration, if (ar) ayahsAr(ch.total_verses) else "${ch.total_verses} ayahs", ar) { go(ch, null) }
            }
            if (searching) {
                if (hits.isEmpty() && named.isEmpty()) item {
                    EmptyNote(if (ar) "لا توجد سورة ولا آية بهذه الكلمات." else "No surah or ayah has these words. Try typing them in Arabic.")
                }
                items(hits, key = { "hit-${it.surah}:${it.ayah}" }) { hit ->
                    val ch = chapter(hit.surah) ?: return@items
                    Column(Modifier.fillMaxWidth().pressRow({ onOpen(ch, hit.ayah) }).padding(horizontal = 4.dp, vertical = 14.dp)) {
                        Text(hit.text, color = sky.ink, fontSize = 22.sp, lineHeight = 36.sp, maxLines = 2, fontFamily = MushafFontFamily, modifier = Modifier.fillMaxWidth(), bypassNumerals = true, textAlign = TextAlign.Right)
                        Spacer(Modifier.height(4.dp))
                        Text(if (ar) "${ch.name} ${hit.ayah}" else "${ch.transliteration} ${hit.surah}:${hit.ayah}", color = sky.inkSoft, fontSize = 14.sp)
                    }
                    io.github.sammynashed.emran.ui.design.GlassDivider()
                }
            }
        }
        if (low) QuranScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(bottom = 124.dp))
    }
}

private fun ayahsAr(n: Int) = if (n % 100 in 3..10) "$n آيات" else "$n آية"

/** My khatmah as 30 small segments, one per juz, each filled as far as it has been read. Opens its garden. */
@Composable
private fun KhatmahLine(k: QuranViewModel.Khatmah, juzRead: List<Float>, ar: Boolean, onOpen: () -> Unit) {
    val sky = LocalSky.current
    Column(Modifier.fillMaxWidth().pressRow(onOpen).padding(horizontal = 4.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (j in 0 until 30) {
                val f = juzRead.getOrNull(j) ?: 0f
                Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(sky.ink.copy(alpha = 0.16f))) {
                    if (f > 0f) Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).fillMaxHeight().background(sky.accent))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(if (ar) "ختمتي: ${k.pages} من ${k.totalPages} صفحة" else "My khatmah: ${k.pages} of ${k.totalPages} pages", color = sky.inkSoft, fontSize = 14.sp)
    }
}

/** One line of the index: a quiet number, the name, and a fact at the far end, over a hairline. */
@Composable
private fun SurahRow(num: Int, name: String, fact: String, surahFace: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    Row(Modifier.fillMaxWidth().pressRow(onClick).heightIn(min = 58.dp).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            num.toString(), color = sky.ink.copy(alpha = 0.58f), fontSize = 15.sp, fontFamily = io.github.sammynashed.emran.ui.theme.InterFontFamily,
            style = TextStyle(fontFeatureSettings = "tnum"), bypassNumerals = true, maxLines = 1, softWrap = false, modifier = Modifier.width(38.dp),
        )
        Text(
            name, color = sky.ink, fontSize = if (surahFace) 24.sp else 19.sp, lineHeight = if (surahFace) 32.sp else 26.sp, fontFamily = if (surahFace) SurahNameFontFamily else null,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Text(fact, color = sky.inkSoft, fontSize = 14.sp, maxLines = 1)
    }
    io.github.sammynashed.emran.ui.design.GlassDivider()
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, color = LocalSky.current.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 32.dp))
}

/** The one search field of the Qur'an tab: the same quiet glass pill on the page and inside each list. */
@Composable
internal fun QuranSearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val sky = LocalSky.current
    val ar = io.github.sammynashed.emran.ui.localization.LocalAppLanguage.current == "ar"
    GlassPanel(modifier.fillMaxWidth(), cornerRadius = 27.dp) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, null, tint = sky.inkSoft, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = sky.inkSoft, fontSize = 16.sp)
                BasicTextField(
                    value = value, onValueChange = onChange, singleLine = true,
                    textStyle = TextStyle(color = sky.ink, fontSize = 17.sp), cursorBrush = SolidColor(sky.ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (value.isNotEmpty()) {
                Icon(Icons.Filled.Close, if (ar) "مسح" else "Clear", tint = sky.inkSoft, modifier = Modifier.size(22.dp).clickable { onChange("") })
            }
        }
    }
}

/** A thin scrollbar on the edge of a list: shows where you are, and dragging it jumps there. */
@Composable
private fun QuranScrollbar(state: androidx.compose.foundation.lazy.LazyListState, modifier: Modifier = Modifier) {
    val info = state.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
    ScrollbarCore(
        total = info.totalItemsCount, visible = info.visibleItemsInfo.size,
        pos = state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset.toFloat() / first,
        jump = { state.scrollToItem(it) }, modifier = modifier,
    )
}

@Composable
private fun ScrollbarCore(total: Int, visible: Int, pos: Float, jump: suspend (Int) -> Unit, modifier: Modifier) {
    val sky = LocalSky.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    if (total == 0 || visible >= total) return
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.width(24.dp)) {
        val thumbH = maxOf(maxHeight * (visible.toFloat() / total), 48.dp)
        val prog = (pos / (total - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
        val thumbY = (maxHeight - thumbH) * prog
        Box(
            Modifier.fillMaxSize().pointerInput(total, visible) {
                detectVerticalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    val f = (change.position.y / size.height).coerceIn(0f, 1f)
                    scope.launch { jump((f * (total - visible)).toInt()) }
                }
            },
        ) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(y = thumbY)
                    .padding(end = 4.dp).width(if (dragging) 8.dp else 4.dp).height(thumbH).clip(CircleShape)
                    .background(sky.ink.copy(alpha = if (dragging) 0.7f else 0.35f)),
            )
        }
    }
}
