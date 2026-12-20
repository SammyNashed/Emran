package io.github.sammynashed.emran.ui.screens

import io.github.sammynashed.emran.ui.design.GlassDialog
import io.github.sammynashed.emran.ui.design.GlassSectionLabel
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.design.glassSurface

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import io.github.sammynashed.emran.ui.design.GlassSegmented
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.Bookmark

import androidx.compose.material.icons.filled.Close

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow

import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.data.assets.AdhkarFolder
import io.github.sammynashed.emran.data.assets.AdhkarItem
import io.github.sammynashed.emran.data.assets.AdhkarRepository
import io.github.sammynashed.emran.data.packs.Packs
import io.github.sammynashed.emran.data.hadith.ArabicText
import io.github.sammynashed.emran.data.hadith.Bookmark
import io.github.sammynashed.emran.data.hadith.Hadith
import io.github.sammynashed.emran.data.hadith.HadithBook
import io.github.sammynashed.emran.data.hadith.HadithBookmarks
import io.github.sammynashed.emran.data.hadith.HadithHit
import io.github.sammynashed.emran.data.hadith.HadithLibrary
import io.github.sammynashed.emran.data.hadith.HadithPackStore
import io.github.sammynashed.emran.data.hadith.PackState
import io.github.sammynashed.emran.ui.components.ItemActions

import io.github.sammynashed.emran.ui.localization.LocalAppLanguage
import io.github.sammynashed.emran.ui.localization.Text

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// -------------------------------------------------------------------------
// Shared pieces
// -------------------------------------------------------------------------

@Composable
private fun HadithRoot(lang: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content
    )
}

/** The standard header (glass back button, title, quiet subtitle), on the screen margin. */
@Composable
private fun HadithTopBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    ScreenHeader(title = title, onBack = onBack, subtitle = subtitle, actions = actions, modifier = Modifier.padding(horizontal = Space.screen))
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    GlassSectionLabel(text, modifier.padding(top = 12.dp))
}

private fun sizeLabel(bytes: Long): String =
    if (bytes >= 1_048_576) "%.1f MB".format(bytes / 1_048_576.0) else "${(bytes + 512) / 1024} KB"

private fun countLabel(n: Int, lang: String): String = if (lang == "ar") "$n حديث" else "%,d hadith".format(n)

private fun shareText(book: HadithBook?, lang: String, h: Hadith): String = buildString {
    append(if (lang != "ar" && h.english.isNotBlank()) h.english else h.arabic)
    append("\n\n— ").append(sourceLine(book, lang, h))
}

/** "Sunan Ibn Majah · 1234 · Sahih · Al-Albani". The number and grade appear only when they are known. */
private fun sourceLine(book: HadithBook?, lang: String, h: Hadith): String =
    listOfNotNull(book?.shortTitle(lang), h.ref.ifBlank { null }, h.gradeLabel(lang)).joinToString(" · ")

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Hadith", text))
}

/** Marks every word of [words] found in [text], ignoring case. English only. */
private fun highlight(text: String, words: List<String>, color: Color): AnnotatedString {
    if (words.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    if (lower.length != text.length) return AnnotatedString(text)
    val marks = BooleanArray(text.length)
    for (w in words) {
        var i = lower.indexOf(w)
        while (i >= 0) {
            for (k in i until i + w.length) marks[k] = true
            i = lower.indexOf(w, i + w.length)
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            var j = i
            while (j < text.length && marks[j] == marks[i]) j++
            val part = text.substring(i, j)
            if (marks[i]) withStyle(SpanStyle(background = color.copy(alpha = 0.35f), fontWeight = FontWeight.SemiBold)) { append(part) }
            else append(part)
            i = j
        }
    }
}

// -------------------------------------------------------------------------
// Library: books, downloads, entry to search and saved
// -------------------------------------------------------------------------

@Composable
fun HadithLibraryScreen(
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    onSearch: () -> Unit,
    onBookmarks: () -> Unit,
    onContinue: (book: String, chapter: Int, number: Int) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val last = remember { LastRead.get(context)?.takeIf { HadithLibrary.book(context, it.first)?.let { b -> HadithLibrary.isInstalled(context, b) } == true } }
    val states by HadithPackStore.states.collectAsState()
    // A delete does not always change the download states (a book that was never downloading stays Idle), so
    // the pack change counter is part of the key too. Without it the list stayed stale until the screen was reopened.
    val packChanges by Packs.changes.collectAsState()
    val bookmarks by HadithBookmarks.all.collectAsState()
    LaunchedEffect(Unit) { HadithBookmarks.ensureLoaded(context) }

    // The installed check is a stat() per book; re-run whenever a download or a delete changes anything.
    val rows = remember(states, packChanges) { HadithLibrary.books(context).map { it to HadithLibrary.isInstalled(context, it) } }
    val ready = rows.filter { it.second }.map { it.first }
    val available = rows.filter { !it.second }.map { it.first }
    val downloadedBytes = ready.filter { !it.bundled }.sumOf { it.bytes }
    var confirmDelete by remember { mutableStateOf<HadithBook?>(null) }
    val full = { androidx.compose.foundation.lazy.grid.GridItemSpan(1) }

    HadithRoot(lang) {
        Column(Modifier.fillMaxSize()) {
            HadithTopBar(
                title = if (lang == "ar") "الأحاديث" else "Hadith",
                onBack = onBack
            )
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                item(span = { full() }) {
                    EntryChip(
                        icon = Icons.Default.Search,
                        label = if (lang == "ar") "ابحث، أو اكتب رقم الحديث" else "Search, or type a hadith number",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSearch
                    )
                }
                if (last != null) item(span = { full() }) {
                    val bookName = HadithLibrary.book(context, last.first)?.shortTitle(lang) ?: ""
                    EntryChip(
                        icon = Icons.Default.Bookmark,
                        label = (if (lang == "ar") "تابع القراءة · " else "Continue · ") + bookName +
                            if (last.third >= 0) " #${last.third}" else "",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onContinue(last.first, last.second, last.third) }
                    )
                }
                item(span = { full() }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        EntryChip(
                            icon = Icons.Default.Bookmark,
                            label = (if (lang == "ar") "المحفوظات" else "Saved") +
                                if (bookmarks.isNotEmpty()) " · ${bookmarks.size}" else "",
                            modifier = Modifier.weight(1f),
                            onClick = onBookmarks
                        )
                    }
                }
                item(span = { full() }) {
                    Text(
                        text = if (lang == "ar") "الأحاديث الصحيحة فقط: البخاري ومسلم، ومن السنن ما صحّحه الألباني ولم يضعّفه أحد من العلماء المذكورين في مصادرنا. بعض الأحاديث بلا رقم حتى نتأكد منه."
                        else "Sahih hadith only: Bukhari and Muslim, and from the Sunan what Al-Albani graded sahih and no scholar listed in our sources graded weak. Some hadith show no number until we can confirm it.",
                        color = LocalSky.current.inkSoft,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }
                item(span = { full() }) { SectionLabel(if (lang == "ar") "جاهزة للقراءة" else "Ready to read") }
                gridItems(ready, key = { "r-" + it.id }) { book ->
                    HadithBookCard(
                        modifier = if (book.id == ready.first().id) Modifier else Modifier,
                        book = book,
                        lang = lang,
                        subtitle = countLabel(book.hadiths, lang),
                        installed = true,
                        state = PackState.Idle,
                        onClick = { onOpenBook(book.id) },
                        onDownload = {},
                        onRemove = if (book.bundled) null else ({ confirmDelete = book })
                    )
                }
                if (available.isNotEmpty()) {
                    item(span = { full() }) {
                        Column {
                            SectionLabel(if (lang == "ar") "تنزيل المزيد" else "Download more")
                            Text(
                                text = if (lang == "ar") "تُحمَّل عند طلبك فقط، وتبقى على جهازك."
                                else "Fetched only when you tap, then kept on your device. Nothing runs in the background.",
                                color = LocalSky.current.inkSoft,
                                fontSize = 14.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }
                    gridItems(available, key = { "a-" + it.id }) { book ->
                        HadithBookCard(
                            book = book,
                            lang = lang,
                            subtitle = countLabel(book.hadiths, lang) + " · " + sizeLabel(book.bytes),
                            installed = false,
                            state = states[book.id] ?: PackState.Idle,
                            onClick = {},
                            onDownload = { HadithPackStore.start(context, book) },
                            onRemove = null
                        )
                    }
                }
                if (downloadedBytes > 0) {
                    item(span = { full() }) {
                        Text(
                            text = (if (lang == "ar") "الكتب المحمّلة تشغل " else "Downloaded books use ") + sizeLabel(downloadedBytes),
                            color = LocalSky.current.inkSoft,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }

    confirmDelete?.let { book ->
        GlassDialog(
            onDismiss = { confirmDelete = null },
            title = if (lang == "ar") "حذف ${book.titleAr}؟" else "Remove ${book.titleEn}?",
            subtitle = if (lang == "ar") "سيُحرَّر ${sizeLabel(book.bytes)}، ويمكنك تنزيله مجددًا متى شئت. تبقى المحفوظات كما هي."
            else "This frees ${sizeLabel(book.bytes)}. You can download it again any time; your bookmarks are kept.",
            confirmLabel = if (lang == "ar") "حذف" else "Remove",
            onConfirm = { HadithPackStore.delete(context, book); confirmDelete = null },
            dismissLabel = if (lang == "ar") "إلغاء" else "Cancel",
        ) { }
    }
}

/**
 * A collection as one line. An installed book opens on tap; one that is not installed shows its size and a
 * download mark that turns into a progress ring while it transfers.
 */
@Composable
private fun HadithBookCard(
    modifier: Modifier = Modifier,
    book: HadithBook,
    lang: String,
    subtitle: String,
    installed: Boolean,
    state: PackState,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val sky = LocalSky.current
    val ar = lang == "ar"
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().pressRow({ if (installed) onClick() else if (state !is PackState.Downloading) onDownload() })
                .heightIn(min = 68.dp).padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    book.shortTitle(lang), color = sky.ink, fontSize = if (ar) 22.sp else 19.sp, lineHeight = if (ar) 30.sp else 25.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, fontFamily = if (ar) SurahNameFontFamily else null,
                )
                if (state is PackState.Failed) Text(if (ar) "تعذّر التنزيل. اضغط للمحاولة" else "Failed. Tap to retry", color = Color(0xFFFF8A80), fontSize = 14.sp)
                else Text(if (!ar && book.isSelection) "Sahih selection, $subtitle" else subtitle, color = sky.inkSoft, fontSize = 14.sp)
            }
            Box(Modifier.size(48.dp), Alignment.Center) {
                when {
                    state is PackState.Downloading -> CircularProgressIndicator(progress = { state.fraction }, modifier = Modifier.size(24.dp), strokeWidth = 3.dp, color = sky.ink)
                    !installed -> Icon(Icons.Default.Download, if (ar) "تنزيل" else "Download", tint = sky.ink, modifier = Modifier.size(23.dp))
                    onRemove != null -> IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, if (ar) "حذف" else "Remove", tint = sky.inkSoft, modifier = Modifier.size(20.dp)) }
                    else -> Unit
                }
            }
        }
        io.github.sammynashed.emran.ui.design.GlassDivider()
    }
}

@Composable
private fun EntryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressRow(onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(icon, contentDescription = null, tint = LocalSky.current.ink.copy(alpha = 0.85f), modifier = Modifier.size(23.dp))
        Text(label, color = LocalSky.current.ink, fontSize = 18.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Where the reader stopped, so the Hadith page can offer one tap back to it. */
private object LastRead {
    private fun prefs(c: Context) = c.getSharedPreferences("emran_hadith_last", Context.MODE_PRIVATE)
    fun save(c: Context, book: String, chapter: Int, number: Int) =
        prefs(c).edit().putString("book", book).putInt("chapter", chapter).putInt("number", number).apply()
    fun get(c: Context): Triple<String, Int, Int>? {
        val p = prefs(c)
        val b = p.getString("book", null) ?: return null
        return Triple(b, p.getInt("chapter", 0), p.getInt("number", -1))
    }
}

// -------------------------------------------------------------------------
// Chapters of a book
// -------------------------------------------------------------------------

@Composable
fun HadithBookScreen(bookId: String, onBack: () -> Unit, onOpenChapter: (Int) -> Unit) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val book = remember(bookId) { HadithLibrary.book(context, bookId) }
    val pack by produceState<io.github.sammynashed.emran.data.hadith.HadithPack?>(null, bookId) {
        value = withContext(Dispatchers.IO) { HadithLibrary.pack(context, bookId) }
    }

    HadithRoot(lang) {
        Column(Modifier.fillMaxSize()) {
            HadithTopBar(
                title = book?.shortTitle(lang) ?: "",
                subtitle = book?.let { (if (lang != "ar" && it.isSelection) "Sahih selection · " else "") + countLabel(it.hadiths, lang) },
                onBack = onBack
            )
            val chapters = pack?.chapters
            if (chapters == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = LocalSky.current.ink) }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = 120.dp)) {
                    items(chapters, key = { it.id }) { ch ->
                        val sky = LocalSky.current
                        Row(
                            Modifier.fillMaxWidth().pressRow({ onOpenChapter(ch.id) }).heightIn(min = 62.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text((chapters.indexOf(ch) + 1).toString(), color = sky.ink.copy(alpha = 0.58f), fontSize = 15.sp, bypassNumerals = true, maxLines = 1, softWrap = false, modifier = Modifier.width(40.dp))
                            Text(
                                ch.title(lang), color = sky.ink, fontSize = if (lang == "ar") 20.sp else 18.sp, lineHeight = if (lang == "ar") 30.sp else 25.sp,
                                fontFamily = if (lang == "ar") SurahNameFontFamily else null, maxLines = 3, overflow = TextOverflow.Ellipsis, bypassNumerals = true,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            Text(ch.count.toString(), color = sky.inkSoft, fontSize = 14.sp, bypassNumerals = true)
                        }
                        io.github.sammynashed.emran.ui.design.GlassDivider()
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// Reading a chapter
// -------------------------------------------------------------------------

@Composable
fun HadithChapterScreen(bookId: String, chapterId: Int, focusNumber: Int?, onBack: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val book = remember(bookId) { HadithLibrary.book(context, bookId) }
    val bookmarks by HadithBookmarks.all.collectAsState()
    LaunchedEffect(Unit) { HadithBookmarks.ensureLoaded(context) }

    val chapterInfo = remember(bookId, chapterId) { HadithLibrary.pack(context, bookId)?.chapter(chapterId) }
    val hadiths by produceState<List<Hadith>?>(null, bookId, chapterId) {
        value = withContext(Dispatchers.IO) { HadithLibrary.chapter(context, bookId, chapterId) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(hadiths) {
        val list = hadiths ?: return@LaunchedEffect
        val idx = if (focusNumber == null) -1 else list.indexOfFirst { it.number == focusNumber }
        if (idx >= 0) listState.scrollToItem(idx)
    }
    LaunchedEffect(hadiths) {
        val list = hadiths ?: return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.collect { i ->
            list.getOrNull(i)?.let { LastRead.save(context, bookId, chapterId, it.number) }
        }
    }

    HadithRoot(lang) {
        Column(Modifier.fillMaxSize()) {
            val chapterTitle = chapterInfo?.title(lang) ?: ""
            HadithTopBar(
                title = chapterTitle,
                subtitle = book?.shortTitle(lang)?.takeIf { it != chapterTitle },
                onBack = onBack
            )
            val list = hadiths
            if (list == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = LocalSky.current.ink) }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(list, key = { it.number }) { h ->
                        val key = Bookmark.hadithKey(bookId, chapterId, h.number)
                        HadithCard(
                            hadith = h,
                            sourceLabel = sourceLine(book, lang, h),
                            lang = lang,
                            bookmarked = bookmarks.any { it.key == key },
                            focused = h.number == focusNumber,
                            onToggleBookmark = { HadithBookmarks.toggleHadith(context, bookId, chapterId, h.number) },
                            onCopy = { copyToClipboard(context, shareText(book, lang, h)) },
                            onShare = {
                                io.github.sammynashed.emran.ui.share.PaperShare.shareHadith(
                                    context, book, lang, h, shareText(book, lang, h)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HadithCard(
    hadith: Hadith,
    sourceLabel: String,
    lang: String,
    bookmarked: Boolean,
    focused: Boolean,
    onToggleBookmark: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalSky.current.ink
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focused) Modifier.clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = 0.08f)).padding(horizontal = 12.dp) else Modifier)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // No pill rather than a guessed number.
            if (hadith.ref.isNotBlank()) {
                    Text("#${hadith.ref}", color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, bypassNumerals = true)
            }
            hadith.gradeLabel(lang)?.let { label ->
                Spacer(Modifier.width(8.dp))
                Text(label, color = LocalSky.current.inkSoft, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            ItemActions(
                bookmarked = bookmarked,
                onToggleBookmark = onToggleBookmark,
                onCopy = onCopy,
                onShare = onShare
            )
        }
        Spacer(Modifier.height(8.dp))

        // One language, the app's. Arabic only where a hadith has no translation.
        if (lang != "ar" && hadith.english.isNotBlank()) {
            if (hadith.narrator.isNotBlank()) {
                Text(
                    text = hadith.narrator,
                    color = accent.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 21.sp,
                    bypassNumerals = true
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = hadith.text,
                color = LocalSky.current.ink,
                fontSize = 17.sp,
                lineHeight = 27.sp,
                bypassNumerals = true
            )
        } else {
            Text(
                text = hadith.arabic,
                color = LocalSky.current.ink,
                fontSize = 21.sp,
                lineHeight = 36.sp,
                fontFamily = SurahNameFontFamily,
                textAlign = TextAlign.Right,
                modifier = Modifier.fillMaxWidth(),
                bypassNumerals = true
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = sourceLabel,
            color = LocalSky.current.inkSoft,
            fontSize = 13.sp,
            bypassNumerals = true
        )
        Spacer(Modifier.height(14.dp))
        io.github.sammynashed.emran.ui.design.GlassDivider()
    }
}

// -------------------------------------------------------------------------
// Search: hadith and adhkar together
// -------------------------------------------------------------------------

private class DhikrHit(val folder: AdhkarFolder, val item: AdhkarItem)

private fun searchAdhkar(folders: List<AdhkarFolder>, query: String, limit: Int = 40): List<DhikrHit> {
    val arabic = query.any { it in '؀'..'ۿ' }
    val words = (if (arabic) ArabicText.normalize(query) else query.lowercase())
        .split(' ', '\t').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    val out = ArrayList<DhikrHit>()
    for (f in folders) for (i in f.items) {
        val hay = if (arabic) ArabicText.normalize(i.textAr)
        else "${i.textEn} ${i.transliteration.orEmpty()} ${i.source.orEmpty()}".lowercase()
        if (words.all { hay.contains(it) }) {
            out += DhikrHit(f, i)
            if (out.size >= limit) return out
        }
    }
    return out
}

@Composable
fun HadithSearchScreen(
    onBack: () -> Unit,
    onOpenHadith: (bookId: String, chapterId: Int, number: Int) -> Unit,
    onOpenDhikr: (folderId: String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<HadithHit>>(emptyList()) }
    var dhikr by remember { mutableStateOf<List<DhikrHit>>(emptyList()) }
    var scanned by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    // Hadith and adhkar are different things: each has its own tab, and they never share a list.
    var tab by remember { mutableStateOf("hadith") }
    val focus = remember { FocusRequester() }
    val folders by produceState<List<AdhkarFolder>>(emptyList()) { value = AdhkarRepository.loadAdhkar(context) }
    val installedCount = remember { HadithLibrary.installedBooks(context).size }
    val totalBooks = remember { HadithLibrary.books(context).size }

    LaunchedEffect(Unit) { focus.requestFocus() }
    // Restarts (and so cancels the running scan) on every change of the text.
    LaunchedEffect(query, folders) {
        val q = query.trim()
        if (q.length < 2 && !q.all { it.isDigit() && q.isNotEmpty() }) {
            hits = emptyList(); dhikr = emptyList(); searching = false
            return@LaunchedEffect
        }
        delay(250)
        searching = true
        dhikr = if (q.all { it.isDigit() }) emptyList() else withContext(Dispatchers.Default) { searchAdhkar(folders, q) }
        HadithLibrary.search(context, q) { h, s, t -> hits = h; scanned = s; total = t }
        searching = false
    }

    val words = remember(query) { query.trim().lowercase().split(' ').filter { it.isNotEmpty() } }
    val arabicQuery = query.any { it in '؀'..'ۿ' }

    HadithRoot(lang) {
        Column(Modifier.fillMaxSize()) {
            HadithTopBar(title = if (lang == "ar") "بحث" else "Search", onBack = onBack)
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        when {
                            tab == "adhkar" -> if (lang == "ar") "ابحث في الأذكار…" else "Search adhkar…"
                            lang == "ar" -> "ابحث، أو اكتب رقم الحديث"
                            else -> "Search, or type a hadith number"
                        },
                        color = LocalSky.current.inkSoft, fontSize = 14.sp
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LocalSky.current.inkSoft) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = LocalSky.current.inkSoft)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {}),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = LocalSky.current.ink.copy(alpha = 0.08f),
                    unfocusedContainerColor = LocalSky.current.ink.copy(alpha = 0.06f),
                    focusedTextColor = LocalSky.current.ink,
                    unfocusedTextColor = LocalSky.current.ink,
                    cursorColor = LocalSky.current.ink,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.screen)
                    .focusRequester(focus)
            )
            Spacer(Modifier.height(8.dp))
            // Laid out left to right, so in Arabic the first tab sits on the right.
            val tabs = listOf(
                "hadith" to (if (lang == "ar") "الأحاديث" else "Hadith") + if (hits.isNotEmpty()) " · ${hits.size}" else "",
                "adhkar" to (if (lang == "ar") "الأذكار" else "Adhkar") + if (dhikr.isNotEmpty()) " · ${dhikr.size}" else "",
            )
            GlassSegmented(
                options = if (lang == "ar") tabs.reversed() else tabs,
                selectedKey = tab,
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.screen),
            )
            Spacer(Modifier.height(8.dp))

            val status = when {
                query.isBlank() -> ""
                query.trim().length < 2 && !query.trim().all { it.isDigit() && query.isNotEmpty() } ->
                    if (lang == "ar") "اكتب حرفين على الأقل" else "Type at least two letters."
                searching -> if (lang == "ar") "جارٍ البحث… $scanned/$total" else "Searching… $scanned of $total books"
                tab == "adhkar" && dhikr.isEmpty() -> if (lang == "ar") "لا نتائج في الأذكار" else "No results in adhkar."
                tab == "hadith" && hits.isEmpty() -> if (lang == "ar") "لا نتائج في الأحاديث" else "No results in hadith."
                else -> ""
            }
            if (status.isNotEmpty()) {
                Text(status, color = LocalSky.current.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 24.dp))
            }
            if (installedCount < totalBooks && query.isNotBlank()) {
                Text(
                    text = if (lang == "ar") "البحث في $installedCount من $totalBooks كتابًا — نزّل المزيد من قسم الأحاديث."
                    else "Searching $installedCount of $totalBooks books. Download more from the Hadith page to widen it.",
                    color = LocalSky.current.inkSoft, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == "adhkar") {
                    items(dhikr) { d ->
                        ResultCard(
                            title = if (lang == "ar") d.folder.titleAr else d.folder.titleEn,
                            body = if (lang == "ar") AnnotatedString(d.item.textAr) else highlight(d.item.textEn, words, LocalSky.current.ink),
                            arabic = lang == "ar",
                            onClick = { onOpenDhikr(d.folder.id) }
                        )
                    }
                }
                if (tab == "hadith") {
                    items(hits, key = { "${it.bookId}|${it.chapter.id}|${it.hadith.number}" }) { hit ->
                        val book = HadithLibrary.book(context, hit.bookId)
                        val showArabic = lang == "ar" || arabicQuery || hit.hadith.english.isBlank()
                        ResultCard(
                            title = listOfNotNull(book?.shortTitle(lang) ?: hit.bookId, hit.hadith.ref.ifBlank { null }).joinToString(" · "),
                            body = if (showArabic) AnnotatedString(hit.hadith.arabic)
                            else highlight(hit.hadith.english, words, LocalSky.current.ink),
                            arabic = showArabic,
                            onClick = { onOpenHadith(hit.bookId, hit.chapter.id, hit.hadith.number) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(title: String, body: AnnotatedString, arabic: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressRow(onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(title, color = LocalSky.current.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, bypassNumerals = true)
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            color = LocalSky.current.inkSoft,
            fontSize = if (arabic) 19.sp else 16.sp,
            lineHeight = if (arabic) 32.sp else 24.sp,
            fontFamily = if (arabic) SurahNameFontFamily else null,
            textAlign = if (arabic) TextAlign.Right else null,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            bypassNumerals = true
        )
    }
}

// -------------------------------------------------------------------------
// Hadith of the day, for the home screen
// -------------------------------------------------------------------------

