package io.github.sammynashed.emran.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.R
import io.github.sammynashed.emran.data.khatmah.GroupKhatmah
import io.github.sammynashed.emran.data.khatmah.JuzState
import io.github.sammynashed.emran.data.khatmah.KhatmahStore
import io.github.sammynashed.emran.data.khatmah.KhatmahSync
import io.github.sammynashed.emran.data.khatmah.Member
import io.github.sammynashed.emran.ui.design.DockTab
import io.github.sammynashed.emran.ui.design.GlassButton
import io.github.sammynashed.emran.ui.design.GlassDialog
import io.github.sammynashed.emran.ui.design.GlassDock
import io.github.sammynashed.emran.ui.design.GlassIconButton
import io.github.sammynashed.emran.ui.design.GlassPanel
import io.github.sammynashed.emran.ui.design.GlassSectionLabel
import io.github.sammynashed.emran.ui.design.GlassSegmented
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.Radius
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.glassEntrance
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.localization.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Group khatmah. It lives on Emran's own sky and glass like every other page (no separate artwork), with three tabs
 * on the same liquid-glass dock as Home: Juz (the 30 juz), Friends (invite, news, leaderboard) and Stats
 * (you or the group). "+" (Juz) takes and marks juz; the Friends tab is where friends and members are added.
 * A juz belongs to whoever took it first until they discard it (GroupKhatmah enforces that; the screens only show it).
 */

/* ================================================================ small helpers */

private fun tr(ar: Boolean, en: String, arabic: String) = if (ar) arabic else en

private val AVATARS = listOf(
    R.drawable.khatmah_avatar_0, R.drawable.khatmah_avatar_1, R.drawable.khatmah_avatar_2, R.drawable.khatmah_avatar_3,
    R.drawable.khatmah_avatar_4, R.drawable.khatmah_avatar_5, R.drawable.khatmah_avatar_6, R.drawable.khatmah_avatar_7,
    R.drawable.khatmah_avatar_8, R.drawable.khatmah_avatar_9, R.drawable.khatmah_avatar_10, R.drawable.khatmah_avatar_11,
)

private fun membersLabel(n: Int, ar: Boolean) = if (!ar) (if (n == 1) "1 member" else "$n members") else when {
    n == 1 -> "عضو واحد"
    n == 2 -> "عضوان"
    n in 3..10 -> "$n أعضاء"
    else -> "$n عضواً"
}

private fun whenLabel(at: Long, ar: Boolean): String {
    val z = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    val loc = Locale(if (ar) "ar" else "en")
    return if (z.toLocalDate() == LocalDate.now()) tr(ar, "Today", "اليوم") else DateTimeFormatter.ofPattern("d MMM", loc).format(z)
}

private fun copyCode(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("khatmah", code))
}

private fun pasteText(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
}

private fun shareText(context: Context, text: String, ar: Boolean) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, tr(ar, "Share invite", "مشاركة الدعوة")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** The invite as friends should receive it: one line of words, then the code. */
private fun inviteMessage(groupName: String, code: String, ar: Boolean) =
    if (ar) "انضم إلى ختمتنا «$groupName» في تطبيق عمران. الصق هذا الكود في القرآن ← الختمة ← الانضمام بكود:\n$code"
    else "Join our khatmah “$groupName” in Emran. Paste this in Quran > Khatmah > Join with a code:\n$code"

/** The text colour that reads on a solid [LocalSky.ink] fill. */
@Composable
private fun onInk(): Color = if (LocalSky.current.darkInk >= 0.5f) Color.White else Color(0xFF0E1A2B)

/* ================================================================ shared pieces */

@Composable
private fun KhatmahPage(
    ar: Boolean,
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = title, onBack = onBack, modifier = Modifier.padding(horizontal = Space.screen), subtitle = subtitle, actions = actions)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen).padding(bottom = 132.dp),
            content = content,
        )
    }
}

/** A calm banner that slides down from the top for a few seconds. */
@Composable
private fun Banner(text: String?, onDone: () -> Unit) {
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 64.dp),
    ) {
        var shown by remember { mutableStateOf(text.orEmpty()) }
        if (text != null) shown = text
        LaunchedEffect(text) { if (text != null) { delay(4200); onDone() } }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            GlassPanel(Modifier.padding(horizontal = Space.screen), cornerRadius = Radius.control + 6.dp, lens = false) {
                Text(shown, color = LocalSky.current.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier.fillMaxWidth(), cornerRadius = Radius.row) { Column(Modifier.fillMaxWidth().padding(18.dp), content = content) }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, value: String? = null, onClick: () -> Unit) {
    val sky = LocalSky.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(icon, null, tint = sky.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, color = sky.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value != null) Text(value, color = sky.inkSoft, fontSize = 15.sp)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(0.7.dp).background(LocalSky.current.ink.copy(alpha = 0.14f)))
}

/** A member's animal avatar, round, with an optional ring (me). */
@Composable
private fun Mascot(avatar: Int, size: Dp, ring: Boolean = false) {
    val sky = LocalSky.current
    Image(
        painterResource(AVATARS[avatar.mod(AVATARS.size)]), null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape).background(sky.ink.copy(alpha = 0.08f))
            .then(if (ring) Modifier.border(2.dp, sky.ink, CircleShape) else Modifier),
    )
}

/** Three overlapping avatars, the "friends" look. */
@Composable
private fun MascotCluster(avatars: List<Int>, size: Dp = 40.dp) {
    val sky = LocalSky.current
    Row(horizontalArrangement = Arrangement.spacedBy(-(size / 3))) {
        avatars.take(3).forEach { a ->
            Box(Modifier.size(size + 4.dp).clip(CircleShape).background(sky.ink.copy(alpha = 0.2f)).padding(2.dp)) { Mascot(a, size) }
        }
    }
}

/** The 12 avatars a member can pick. */
@Composable
private fun MascotPicker(selected: Int, onPick: (Int) -> Unit) {
    val sky = LocalSky.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0 until 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in row * 6 until row * 6 + 6) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .then(if (i == selected) Modifier.border(3.dp, sky.ink, CircleShape) else Modifier)
                            .padding(if (i == selected) 3.dp else 0.dp).clickable { onPick(i) },
                    ) { Mascot(i, 42.dp) }
                }
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val sky = LocalSky.current
    Row(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(Radius.control)).background(sky.ink.copy(alpha = 0.08f)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, color = sky.inkSoft, fontSize = 16.sp)
            BasicTextField(value, onChange, singleLine = true, textStyle = TextStyle(color = sky.ink, fontSize = 17.sp), cursorBrush = SolidColor(sky.ink), modifier = Modifier.fillMaxWidth())
        }
        trailing?.invoke()
    }
}

/** A ring with "done / total" in the middle. */
@Composable
private fun ProgressRing(done: Int, total: Int, size: Dp, stroke: Dp, label: TextUnit) {
    val sky = LocalSky.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = stroke.toPx()
            val arc = Size(this.size.width - s, this.size.height - s)
            drawArc(sky.ink.copy(alpha = 0.14f), 0f, 360f, false, Offset(s / 2, s / 2), arc, style = Stroke(s))
            if (done > 0) drawArc(sky.ink, -90f, 360f * done / total.coerceAtLeast(1), false, Offset(s / 2, s / 2), arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        Text("$done", color = sky.ink, fontSize = label, fontWeight = FontWeight.Medium)
    }
}

/* ================================================================ list of groups */

@Composable
fun GroupKhatmahListScreen(
    lang: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    /** My own khatmah, per juz 0..1 (from the muṣḥaf reading); empty hides the card. */
    mine: List<Float> = emptyList(),
    onOpenMine: () -> Unit = {},
) {
    val ar = lang == "ar"
    val sky = LocalSky.current
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    var refresh by remember { mutableStateOf(0) }
    val groups = remember(refresh) { store.groups() }
    var dialog by remember { mutableStateOf<String?>(null) } // "create" or "join"

    // Bring every group up to date quietly, so the counts here are right.
    LaunchedEffect(groups.size) {
        var changed = false
        groups.forEach { g -> KhatmahSync.sync(context, g.group.id)?.let { c -> if (c.after != c.before || c.ended) changed = true } }
        if (changed) refresh++
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        KhatmahPage(ar, tr(ar, "Khatmah", "الختمة"), tr(ar, "Read the Qur'an together, juz by juz", "اختموا القرآن معًا، جزءًا جزءًا"), onBack) {
            if (mine.size == GroupKhatmah.JUZ_COUNT) {
                val done = mine.count { it >= 0.999f }
                GlassPanel(Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
                    ActionRow(Icons.AutoMirrored.Outlined.MenuBook, tr(ar, "My khatmah", "ختمتي"), tr(ar, "$done of 30", "$done من ٣٠"), onOpenMine)
                }
                Spacer(Modifier.height(20.dp))
            }

            if (groups.isNotEmpty()) {
                GlassSectionLabel(tr(ar, "YOUR GROUPS", "مجموعاتك"))
                GlassPanel(Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
                    Column(Modifier.fillMaxWidth()) {
                        groups.forEachIndexed { i, saved ->
                            if (i > 0) Divider()
                            val g = saved.group
                            ActionRow(Icons.Outlined.Group, g.name, "${g.doneCount}/30 · ${membersLabel(g.activeMembers.size, ar)}") { onOpen(g.id) }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    MascotCluster(listOf(1, 6, 7), 34.dp)
                    Spacer(Modifier.width(18.dp))
                    Text(
                        tr(ar, "Make a group, send the invite to your friends, and take a juz each. You see who is reading what, and when the whole Qur'an is finished.",
                            "أنشئ مجموعة وأرسل الدعوة لأصدقائك، وليأخذ كلٌّ منكم جزءًا. ترون من يقرأ ماذا، ومتى يكتمل القرآن كله."),
                        color = sky.inkSoft, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(20.dp))
            }

            GlassPanel(Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
                Column(Modifier.fillMaxWidth()) {
                    ActionRow(Icons.Filled.Add, tr(ar, "Create a group", "إنشاء مجموعة")) { dialog = "create" }
                    Divider()
                    ActionRow(Icons.Outlined.GroupAdd, tr(ar, "Join with a code", "الانضمام بكود")) { dialog = "join" }
                }
            }
        }

        dialog?.let { which ->
            ProfileDialog(
                ar = ar, join = which == "join", onDismiss = { dialog = null },
                onSubmit = { groupOrCode, myName, avatar ->
                    if (which == "create") {
                        val created = store.createGroup(groupOrCode, myName, avatar, System.currentTimeMillis())
                        KhatmahSync.schedule(context)
                        dialog = null; refresh++; onOpen(created.group.id); null
                    } else store.importCode(groupOrCode, myName, avatar).fold(
                        onSuccess = { joined -> KhatmahSync.schedule(context); dialog = null; refresh++; onOpen(joined.group.id); null },
                        onFailure = { tr(ar, "That code is damaged or cut off", "الكود غير صالح أو ناقص") },
                    )
                },
            )
        }
    }
}

/** Create or join: the group's name (or the invite code), my name, my avatar. Returns an error text, or null when done. */
@Composable
private fun ProfileDialog(ar: Boolean, join: Boolean, onDismiss: () -> Unit, onSubmit: (String, String, Int) -> String?) {
    val context = LocalContext.current
    val sky = LocalSky.current
    val prefs = remember { context.getSharedPreferences("khatmah_ui", Context.MODE_PRIVATE) }
    var first by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(prefs.getString("name", "").orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf(prefs.getInt("avatar", 1)) }
    var error by remember { mutableStateOf<String?>(null) }
    GlassDialog(
        onDismiss = onDismiss,
        title = if (join) tr(ar, "Join a group", "الانضمام لمجموعة") else tr(ar, "Create a group", "إنشاء مجموعة"),
        confirmLabel = if (join) tr(ar, "Join", "انضمام") else tr(ar, "Create", "إنشاء"),
        dismissLabel = tr(ar, "Cancel", "إلغاء"),
        onConfirm = {
            if (first.isBlank()) error = if (join) tr(ar, "Paste the invite code", "الصق كود الدعوة") else tr(ar, "Give the group a name", "اكتب اسمًا للمجموعة")
            else if (name.isBlank()) error = tr(ar, "Write your name", "اكتب اسمك")
            else {
                prefs.edit().putString("name", name.trim()).putInt("avatar", avatar).apply()
                error = onSubmit(first.trim(), name.trim(), avatar)
            }
        },
    ) {
        Field(
            first, { first = it; error = null },
            if (join) tr(ar, "Invite code", "كود الدعوة") else tr(ar, "Group name", "اسم المجموعة"),
            trailing = if (join) ({
                androidx.compose.material3.Icon(Icons.Outlined.ContentPaste, tr(ar, "Paste", "لصق"), tint = sky.ink, modifier = Modifier.size(22.dp).clickable { first = pasteText(context); error = null })
            }) else null,
        )
        Spacer(Modifier.height(12.dp))
        Field(name, { name = it; error = null }, tr(ar, "Your name", "اسمك"))
        Spacer(Modifier.height(16.dp))
        Text(tr(ar, "Your avatar", "صورتك"), color = sky.inkSoft, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        MascotPicker(avatar) { avatar = it }
        error?.let { Spacer(Modifier.height(12.dp)); Text(it, color = Color(0xFFE5604F), fontSize = 14.sp) }
    }
}

/* ================================================================ one group: Juz / Friends / Stats */

@Composable
fun GroupKhatmahDetailScreen(lang: String, groupId: String, onBack: () -> Unit, onOpenJuz: (Int) -> Unit = {}) {
    val ar = lang == "ar"
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    var saved by remember(groupId) { mutableStateOf(store.load(groupId)) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var banner by remember { mutableStateOf<String?>(null) }
    var selJuz by rememberSaveable(groupId) { mutableStateOf(firstJuzToShow(store.load(groupId)?.group ?: GroupKhatmah(groupId, ""), store.load(groupId)?.myMemberId)) }
    var showMark by remember { mutableStateOf(false) }
    var celebrate by remember { mutableStateOf<Int?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val current = saved
    if (current == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val group = current.group
    val me = current.myMemberId
    val names = group.displayNames()

    // Live sync while the group is open: now, every 20 s, and right after I change a juz.
    var syncNow by remember { mutableStateOf(0) }
    LaunchedEffect(groupId) {
        KhatmahSync.schedule(context)
        while (true) {
            KhatmahSync.sync(context, groupId)?.let { c ->
                if (c.ended) { khatmahEnded(context, c.before.name, ar); saved = null; return@let }
                if (c.after != c.before) {
                    saved = store.load(groupId)
                    khatmahNews(context, c, ar, notify = false)?.let { banner = it }
                }
            }
            kotlinx.coroutines.withTimeoutOrNull(20_000) { androidx.compose.runtime.snapshotFlow { syncNow }.first { it > 0 } }
            syncNow = 0
        }
    }

    /** Applies one change as me. False (and a message) when the juz belongs to someone else. */
    fun change(juz: Int, state: JuzState): Boolean {
        val r = store.mark(groupId, juz, state, System.currentTimeMillis())
        if (r == null) { banner = tr(ar, "Juz $juz is already taken", "الجزء $juz محجوز"); saved = store.load(groupId); return false }
        saved = r; copied = false; syncNow++
        return true
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        // Back from Friends or Stats returns to the Juz tab first.
        BackHandler(enabled = tab != 0 && !showMark && celebrate == null) { tab = 0 }
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val rtl = ar
                    val forward = (targetState > initialState) != rtl
                    (slideInHorizontally(tween(340)) { w -> if (forward) w / 6 else -w / 6 } + fadeIn(tween(260)))
                        .togetherWith(slideOutHorizontally(tween(260)) { w -> if (forward) -w / 8 else w / 8 } + fadeOut(tween(160)))
                },
                label = "khatmah-tab",
            ) { t ->
                when (t) {
                    0 -> JuzTab(
                        group, names, me, ar, onBack, selected = selJuz, onSelect = { selJuz = it },
                        onSet = { j, state -> if (change(j, state) && state == JuzState.DONE) celebrate = j },
                        onRead = onOpenJuz, onPlus = { showMark = true },
                    )
                    1 -> FriendsTab(
                        group, names, me, ar, copied, onBack,
                        onCopy = { store.shareCode(groupId)?.let { copyCode(context, it); copied = true } },
                        onShare = { store.shareCode(groupId)?.let { shareText(context, inviteMessage(group.name, it, ar), ar) } },
                        onLeave = { confirmLeave = true }, isOwner = store.isOwner(groupId), onEnd = { confirmEnd = true },
                    )
                    else -> StatsTab(group, me, ar, onBack)
                }
            }

            GlassDock(
                tabs = listOf(
                    DockTab("0", tr(ar, "Juz", "الأجزاء"), Icons.Outlined.GridView, Icons.Filled.GridView),
                    DockTab("1", tr(ar, "Friends", "الأصدقاء"), Icons.Outlined.Group, Icons.Filled.Group),
                    DockTab("2", tr(ar, "Stats", "الإحصائيات"), Icons.Outlined.BarChart, Icons.Filled.BarChart),
                ),
                selectedKey = tab.toString(),
                onSelect = { tab = it.toInt() },
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            )

            Banner(banner) { banner = null }
        }

        if (showMark && me != null) {
            MarkDialog(
                group = group, me = me, ar = ar, onDismiss = { showMark = false },
                onConfirm = { take, finish ->
                    showMark = false
                    var ok = true
                    take.forEach { ok = change(it, JuzState.READING) && ok }
                    finish.forEach { ok = change(it, JuzState.DONE) && ok }
                    if (ok && take.isNotEmpty()) banner = tr(ar, "Your juz are kept for you", "حُجزت أجزاؤك")
                    if (finish.isNotEmpty()) celebrate = finish.max()
                },
            )
        }

        celebrate?.let { juz ->
            GlassDialog(
                onDismiss = { celebrate = null },
                title = if (group.isComplete) tr(ar, "The khatmah is complete", "تمّت الختمة") else tr(ar, "Juz $juz finished", "أتممتَ الجزء $juz"),
                subtitle = if (group.isComplete) tr(ar, "Your group finished the whole Qur'an. May Allah accept it from all of you.", "ختمتم القرآن كله معًا. تقبّل الله منكم جميعًا.")
                else tr(ar, "May Allah accept it from you.", "تقبّل الله منك."),
                confirmLabel = tr(ar, "Done", "تم"), onConfirm = { celebrate = null },
            ) {}
        }

        if (confirmLeave) {
            GlassDialog(
                onDismiss = { confirmLeave = false },
                title = tr(ar, "Leave “${group.name}”?", "مغادرة «${group.name}»؟"),
                subtitle = tr(ar, "You leave for good. The juz you are reading go back to the group; the juz you finished stay finished.",
                    "تغادر نهائيًا. الأجزاء التي تقرؤها تعود للمجموعة، والأجزاء التي أتممتها تبقى مكتملة."),
                confirmLabel = tr(ar, "Leave", "مغادرة"), dismissLabel = tr(ar, "Cancel", "إلغاء"),
                onConfirm = {
                    confirmLeave = false
                    scope.launch {
                        if (KhatmahSync.leave(context, groupId)) onBack()
                        else banner = tr(ar, "No connection. Try again", "لا يوجد اتصال. حاول مرة أخرى")
                    }
                },
            ) {}
        }
        if (confirmEnd) {
            GlassDialog(
                onDismiss = { confirmEnd = false },
                title = tr(ar, "End “${group.name}” for everyone?", "إنهاء «${group.name}» للجميع؟"),
                subtitle = tr(ar, "The group and everyone's progress are deleted, for everyone. This cannot be undone.", "تُحذف المجموعة وتقدّم الجميع، ولا يمكن التراجع."),
                confirmLabel = tr(ar, "End for everyone", "إنهاء للجميع"), dismissLabel = tr(ar, "Cancel", "إلغاء"),
                onConfirm = {
                    confirmEnd = false
                    scope.launch {
                        if (KhatmahSync.end(context, groupId)) onBack()
                        else banner = tr(ar, "Couldn't end it. Check the connection", "تعذّر الإنهاء. تأكّد من الاتصال")
                    }
                },
            ) {}
        }
    }
}

/* ---------------------------------------------------------------- Juz: the 30 juz, one glass card each */

/** The first words of each juz, as every reader of the muṣḥaf knows it by (shown in the muṣḥaf's own lettering). */
private val JuzOpening = listOf(
    "الٓمٓ", "سَيَقُولُ", "تِلْكَ ٱلرُّسُلُ", "لَن تَنَالُوا", "وَٱلْمُحْصَنَـٰتُ", "لَا يُحِبُّ ٱللَّهُ",
    "وَإِذَا سَمِعُوا", "وَلَوْ أَنَّنَا", "قَالَ ٱلْمَلَأُ", "وَٱعْلَمُوا", "يَعْتَذِرُونَ", "وَمَا مِن دَآبَّةٍ",
    "وَمَآ أُبَرِّئُ", "رُبَمَا", "سُبْحَـٰنَ ٱلَّذِىٓ", "قَالَ أَلَمْ", "ٱقْتَرَبَ", "قَدْ أَفْلَحَ",
    "وَقَالَ ٱلَّذِينَ", "أَمَّنْ خَلَقَ", "ٱتْلُ مَآ أُوحِىَ", "وَمَن يَقْنُتْ", "وَمَا لِىَ", "فَمَنْ أَظْلَمُ",
    "إِلَيْهِ يُرَدُّ", "حمٓ", "قَالَ فَمَا خَطْبُكُم", "قَدْ سَمِعَ ٱللَّهُ", "تَبَـٰرَكَ ٱلَّذِى", "عَمَّ",
)

/** Which juz the shelf should open on: the one I am reading, else the first free one, else the first. */
private fun firstJuzToShow(group: GroupKhatmah, me: String?): Int =
    GroupKhatmah.JUZ_RANGE.firstOrNull { j -> group.holder(j)?.let { it.by == me && it.state == JuzState.READING } == true }
        ?: GroupKhatmah.JUZ_RANGE.firstOrNull { group.canTake(it) } ?: 1

/**
 * The Juz tab: a shelf of 30 slim glass volumes. The one in the middle rises and glows, its neighbours lift a little,
 * and above the shelf its name is written large, with who has it and the one thing you can do about it.
 */
@Composable
private fun JuzTab(
    group: GroupKhatmah, names: Map<String, String>, me: String?, ar: Boolean, onBack: () -> Unit,
    selected: Int, onSelect: (Int) -> Unit, onSet: (Int, JuzState) -> Unit, onRead: (Int) -> Unit, onPlus: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = group.name, onBack = onBack, modifier = Modifier.padding(horizontal = Space.screen),
            subtitle = "${membersLabel(group.activeMembers.size, ar)} · ${tr(ar, "${group.doneCount} of 30 finished", "أُتمّ ${group.doneCount} من ٣٠")}",
            actions = { if (me != null) GlassIconButton(Icons.Filled.Add, tr(ar, "Take or mark juz", "حجز الأجزاء وتعليمها"), onPlus) },
        )
        JuzHero(selected, group, names, me, ar, onSet, onRead, Modifier.weight(1f).fillMaxWidth().padding(horizontal = Space.screen))
        Shelf(group, names, me, ar, selected, onSelect)
        Spacer(Modifier.height(112.dp)) // the dock
    }
}

/** The selected juz, written large; slides up or down as the shelf moves. */
@Composable
private fun JuzHero(juz: Int, group: GroupKhatmah, names: Map<String, String>, me: String?, ar: Boolean, onSet: (Int, JuzState) -> Unit, onRead: (Int) -> Unit, modifier: Modifier) {
    val sky = LocalSky.current
    AnimatedContent(
        targetState = juz, modifier = modifier,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(320)) { if (up) it / 7 else -it / 7 } + fadeIn(tween(260)))
                .togetherWith(slideOutVertically(tween(220)) { if (up) -it / 7 else it / 7 } + fadeOut(tween(140)))
        },
        contentAlignment = Alignment.Center, label = "juz-hero",
    ) { j ->
        val h = group.holder(j)
        val mine = h != null && h.by == me
        val reading = h?.state == JuzState.READING
        val other = h?.let { group.members[it.by] }
        val who = h?.let { names[it.by] ?: tr(ar, "a member who left", "عضو غادر المجموعة") }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(tr(ar, "JUZ $j", "الجزء $j"), color = sky.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = if (ar) 0.sp else 2.sp)
            Spacer(Modifier.height(6.dp))
            androidx.compose.material3.Text(
                JuzOpening[j - 1], color = sky.ink, fontFamily = MushafFontFamily, fontSize = 46.sp, lineHeight = 64.sp, textAlign = TextAlign.Center, maxLines = 2,
                style = TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (h != null && !mine) { Mascot(other?.avatar ?: 0, 26.dp); Spacer(Modifier.width(8.dp)) }
                Text(
                    when {
                        h == null -> tr(ar, "Free. Take it and it is yours until you let it go.", "متاح. إن أخذته صار لك حتى تتخلّى عنه.")
                        mine && reading -> tr(ar, "You are reading this juz", "أنت تقرأ هذا الجزء")
                        mine -> tr(ar, "You finished this juz", "أتممتَ هذا الجزء")
                        reading -> tr(ar, "$who is reading it", "$who يقرؤه")
                        else -> tr(ar, "$who finished it", "$who أتمّه")
                    },
                    color = sky.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.width(300.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (me != null && h == null) GlassButton(tr(ar, "I will read this juz", "سأقرأ هذا الجزء"), { onSet(j, JuzState.READING) }, filled = true, modifier = Modifier.fillMaxWidth())
                if (mine && reading) GlassButton(tr(ar, "I finished it", "أتممته"), { onSet(j, JuzState.DONE) }, filled = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(tr(ar, "Open in muṣḥaf", "افتحه في المصحف"), { onRead(j) }, filled = false, modifier = Modifier.weight(1f), hPad = 10.dp)
                    if (mine) GlassButton(tr(ar, "Let it go", "تخلَّ عنه"), { onSet(j, JuzState.NONE) }, filled = false, modifier = Modifier.weight(1f), hPad = 10.dp)
                }
            }
        }
    }
}

/** Index of the item nearest the middle of the viewport, or null before the first layout. */
private fun centreIndex(state: LazyListState): Int? {
    val info = state.layoutInfo
    if (info.visibleItemsInfo.isEmpty()) return null
    val c = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - c) }?.index
}

/** 30 volumes on a shelf. Scrolling snaps one into the middle, where it rises; tapping any volume brings it there. */
@Composable
private fun Shelf(group: GroupKhatmah, names: Map<String, String>, me: String?, ar: Boolean, selected: Int, onSelect: (Int) -> Unit) {
    val spineW = 54.dp
    val gap = 10.dp
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 1).coerceIn(0, GroupKhatmah.JUZ_COUNT - 1))
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val currentSelected = androidx.compose.runtime.rememberUpdatedState(selected)
    LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { centreIndex(state) }.collect { idx ->
            if (idx != null && idx + 1 != currentSelected.value) {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onSelect(idx + 1)
            }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(272.dp)) {
        val side = (maxWidth - spineW) / 2
        androidx.compose.foundation.lazy.LazyRow(
            state = state,
            flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(GroupKhatmah.JUZ_COUNT, key = { it }) { i ->
                Spine(
                    juz = i + 1, group = group, names = names, me = me, ar = ar,
                    modifier = Modifier.width(spineW).height(176.dp)
                        .graphicsLayer {
                            val info = state.layoutInfo
                            val it = info.visibleItemsInfo.firstOrNull { x -> x.index == i } ?: return@graphicsLayer
                            val c = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val d = kotlin.math.abs(it.offset + it.size / 2f - c) / (it.size + gap.toPx())
                            val f = (1f - d / 2.4f).coerceIn(0f, 1f)
                            val e = f * f * (3f - 2f * f) // smoothstep: the lift eases in and out
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                            translationY = -e * 30.dp.toPx()
                            scaleX = 1f + 0.2f * e
                            scaleY = 1f + 0.28f * e
                            alpha = 0.55f + 0.45f * e
                            shadowElevation = e * 14.dp.toPx()
                            shape = RoundedCornerShape(18.dp)
                            clip = false
                        }
                        .clickable { scope.launch { state.animateScrollToItem(i) } },
                )
            }
        }
    }
}

/** One volume: a glass slab with a band at each end, its opening word written down the spine, and its number. */
@Composable
private fun Spine(juz: Int, group: GroupKhatmah, names: Map<String, String>, me: String?, ar: Boolean, modifier: Modifier) {
    val sky = LocalSky.current
    val h = group.holder(juz)
    val mine = h != null && h.by == me
    val reading = h?.state == JuzState.READING
    val other = h?.let { group.members[it.by] }
    val fill: Brush; val border: BorderStroke?; val text: Color
    when {
        h == null -> { fill = Brush.verticalGradient(listOf(sky.ink.copy(alpha = 0.16f), sky.ink.copy(alpha = 0.06f))); border = BorderStroke(1.dp, sky.ink.copy(alpha = 0.2f)); text = sky.ink }
        mine && reading -> { fill = Brush.verticalGradient(listOf(sky.ink.copy(alpha = 0.3f), sky.ink.copy(alpha = 0.12f))); border = BorderStroke(2.dp, sky.ink); text = sky.ink }
        mine -> { fill = Brush.verticalGradient(listOf(sky.ink, sky.ink.copy(alpha = 0.82f))); border = null; text = onInk() }
        reading -> { fill = Brush.verticalGradient(listOf(sky.ink.copy(alpha = 0.22f), sky.ink.copy(alpha = 0.1f))); border = BorderStroke(1.dp, sky.ink.copy(alpha = 0.35f)); text = sky.ink }
        else -> { fill = Brush.verticalGradient(listOf(sky.ink.copy(alpha = 0.62f), sky.ink.copy(alpha = 0.42f))); border = null; text = onInk() }
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(fill).then(if (border != null) Modifier.border(border, shape) else Modifier).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // top: who (avatar), or the quiet mark of being mine
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            when {
                h == null -> {}
                mine -> androidx.compose.material3.Icon(if (reading) Icons.AutoMirrored.Outlined.MenuBook else Icons.Filled.Check, null, tint = text, modifier = Modifier.size(18.dp))
                else -> Mascot(other?.avatar ?: 0, 26.dp)
            }
        }
        Box(Modifier.padding(top = 4.dp).width(26.dp).height(1.5.dp).background(text.copy(alpha = 0.3f)))
        // the opening word, written down the spine
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Text(
                JuzOpening[juz - 1], color = text, fontFamily = MushafFontFamily, fontSize = 17.sp, maxLines = 1, softWrap = false,
                textAlign = TextAlign.Center, modifier = Modifier.requiredWidth(116.dp).rotate(90f),
                style = TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
            )
        }
        Box(Modifier.padding(bottom = 4.dp).width(26.dp).height(1.5.dp).background(text.copy(alpha = 0.3f)))
        Text("$juz", color = text.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/* ---------------------------------------------------------------- Friends: add friends, news, leaderboard */

@Composable
private fun FriendsTab(
    group: GroupKhatmah, names: Map<String, String>, me: String?, ar: Boolean, copied: Boolean, onBack: () -> Unit,
    onCopy: () -> Unit, onShare: () -> Unit, onLeave: () -> Unit, isOwner: Boolean, onEnd: () -> Unit,
) {
    val sky = LocalSky.current
    KhatmahPage(ar, tr(ar, "Friends", "الأصدقاء"), group.name, onBack) {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MascotCluster(group.activeMembers.map { it.avatar }.let { if (it.size < 3) it + listOf(1, 6, 7).take(3 - it.size) else it })
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr(ar, "Invite friends", "ادعُ أصدقاءك"), color = sky.ink, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (copied) tr(ar, "Invite copied, send it to them", "تم نسخ الدعوة، أرسلها لهم")
                        else tr(ar, "They join with it and take juz from the free ones", "ينضمّون بها ويأخذون من الأجزاء المتاحة"),
                        color = sky.inkSoft, fontSize = 14.sp,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassButton(tr(ar, "Share the invite", "مشاركة الدعوة"), onShare, filled = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            GlassButton(if (copied) tr(ar, "Copied", "تم النسخ") else tr(ar, "Copy the invite", "نسخ الدعوة"), onCopy, filled = false, modifier = Modifier.fillMaxWidth())
        }

        val news = remember(group) { recentNews(group, ar).take(3) }
        if (news.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            GlassSectionLabel(tr(ar, "LATEST", "آخر الأخبار"))
            Card {
                news.forEach { (m, text, at) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (m != null) Mascot(m.avatar, 30.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(text, color = sky.ink, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 2)
                        Spacer(Modifier.width(8.dp))
                        Text(whenLabel(at, ar), color = sky.inkSoft, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        GlassSectionLabel(tr(ar, "LEADERBOARD (${group.activeMembers.size})", "الترتيب (${group.activeMembers.size})"))
        GlassPanel(Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
            Column(Modifier.fillMaxWidth()) {
                group.activeMembers.sortedWith(compareByDescending<Member> { group.doneBy(it.id) }.thenBy { it.name }).forEachIndexed { rank, m ->
                    if (rank > 0) Divider()
                    val label = names[m.id] ?: m.name
                    val reading = group.heldBy(m.id).filter { group.state(it) == JuzState.READING }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val medal = when (rank) { 0 -> Color(0xFFC9A24B); 1 -> Color(0xFFA7ABB0); 2 -> Color(0xFFB4835A); else -> null }
                        Box(Modifier.size(28.dp).clip(CircleShape).background(medal?.copy(alpha = 0.9f) ?: sky.ink.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                            Text("${rank + 1}", color = if (medal != null) Color.White else sky.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.width(10.dp))
                        Mascot(m.avatar, 44.dp, ring = m.id == me)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (m.id == me) tr(ar, "$label (you)", "$label (أنت)") else label, color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (reading.isNotEmpty()) tr(ar, "Reading juz ${reading.joinToString(", ")}", "يقرأ الجزء ${reading.joinToString("، ")}") else tr(ar, "Not reading now", "لا يقرأ جزءاً الآن"),
                                color = sky.inkSoft, fontSize = 13.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${group.doneBy(m.id)}", color = sky.ink, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                            Text(tr(ar, "finished", "أتمّ"), color = sky.inkSoft, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            GlassButton(tr(ar, "Leave this group", "مغادرة المجموعة"), onLeave, filled = false)
            if (isOwner) { Spacer(Modifier.width(12.dp)); GlassButton(tr(ar, "End for everyone", "إنهاء للجميع"), onEnd, filled = false) }
        }
    }
}

/** Recent finishes in the group, newest first: one line per friend per day. */
private fun recentNews(group: GroupKhatmah, ar: Boolean): List<Triple<Member?, String, Long>> {
    val names = group.displayNames()
    val zone = ZoneId.systemDefault()
    val finished = GroupKhatmah.JUZ_RANGE.mapNotNull { j -> group.holder(j)?.takeIf { it.state == JuzState.DONE }?.let { j to it } }
    return finished
        .groupBy { (_, h) -> h.by to Instant.ofEpochMilli(h.at).atZone(zone).toLocalDate() }
        .map { (key, items) ->
            val who = names[key.first] ?: tr(ar, "A member who left", "عضو غادر المجموعة")
            val juz = items.map { it.first }.sorted()
            val list = juz.joinToString(if (ar) "، " else ", ")
            val text = if (ar) (if (juz.size == 1) "$who أتمّ الجزء $list" else "$who أتمّ الأجزاء $list") else "$who finished juz $list"
            Triple(group.members[key.first], text, items.maxOf { it.second.at })
        }
        .sortedByDescending { it.third }
}

/* ---------------------------------------------------------------- Stats: you or the group */

@Composable
private fun StatsTab(group: GroupKhatmah, me: String?, ar: Boolean, onBack: () -> Unit) {
    val sky = LocalSky.current
    var mine by rememberSaveable { mutableStateOf(me != null) }
    KhatmahPage(ar, tr(ar, "Statistics", "الإحصائيات"), group.name, onBack) {
        if (me != null) {
            GlassSegmented(
                options = listOf("you" to tr(ar, "You", "أنت"), "group" to tr(ar, "Group", "المجموعة")).let { if (ar) it.reversed() else it },
                selectedKey = if (mine) "you" else "group", onSelect = { mine = it == "you" }, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
        }
        val who = if (mine) me else null
        val done = if (who != null) group.doneBy(who) else group.doneCount
        val reading = if (who != null) group.readingBy(who) else group.readingCount
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(done, GroupKhatmah.JUZ_COUNT, 84.dp, 8.dp, 22.sp)
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(if (who != null) tr(ar, "Your progress", "تقدّمك") else tr(ar, "Group progress", "تقدّم المجموعة"), color = sky.inkSoft, fontSize = 14.sp)
                    Text("\u2066$done / ${GroupKhatmah.JUZ_COUNT}\u2069", color = sky.ink, fontSize = 30.sp, fontWeight = FontWeight.Medium)
                    Text(tr(ar, "$reading reading now", "$reading قيد القراءة الآن"), color = sky.inkSoft, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card {
            Text(tr(ar, "Completion trend", "مسار الإتمام"), color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(tr(ar, "Finished juz over the last 7 days", "الأجزاء المُتمّة خلال آخر ٧ أيام"), color = sky.inkSoft, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            TrendChart(group, who, ar)
        }
        Spacer(Modifier.height(14.dp))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Donut(listOf(group.doneCount to sky.ink, group.readingCount to sky.ink.copy(alpha = 0.45f), group.freeCount to sky.ink.copy(alpha = 0.14f)), 84.dp)
                Spacer(Modifier.width(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(ar, "By status", "حسب الحالة"), color = sky.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    LegendRow(sky.ink, tr(ar, "Finished", "أُتمّ"), group.doneCount)
                    LegendRow(sky.ink.copy(alpha = 0.45f), tr(ar, "Reading", "قيد القراءة"), group.readingCount)
                    LegendRow(sky.ink.copy(alpha = 0.2f), tr(ar, "Free", "متاح"), group.freeCount)
                }
            }
        }
    }
}

/** Cumulative finished juz per day for the last 7 days (all members, or one). Follows the reading direction. */
@Composable
private fun TrendChart(group: GroupKhatmah, who: String?, ar: Boolean) {
    val sky = LocalSky.current
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val doneAt = GroupKhatmah.JUZ_RANGE.mapNotNull { group.holder(it) }
        .filter { it.state == JuzState.DONE && (who == null || it.by == who) }
        .map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
    val values = days.map { d -> doneAt.count { !it.isAfter(d) } }
    val top = (values.maxOrNull() ?: 0).coerceAtLeast(4)
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale(if (ar) "ar" else "en"))
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val line = sky.ink
    val grid = sky.ink.copy(alpha = 0.08f)
    Canvas(Modifier.fillMaxWidth().height(88.dp)) {
        val w = size.width; val h = size.height
        for (i in 0..2) drawLine(grid, Offset(0f, h * i / 2f), Offset(w, h * i / 2f), 1.dp.toPx())
        val pts = values.mapIndexed { i, v -> Offset(if (rtl) w - w * i / 6f else w * i / 6f, h - h * v / top.toFloat()) }
        val last = pts.lastIndex
        val path = Path(); val area = Path()
        for (i in 0..last) {
            val p = pts[i]
            if (i == 0) { path.moveTo(p.x, p.y); area.moveTo(p.x, h); area.lineTo(p.x, p.y) } else { path.lineTo(p.x, p.y); area.lineTo(p.x, p.y) }
        }
        area.lineTo(pts[last].x, h); area.close()
        drawPath(area, line.copy(alpha = 0.1f))
        drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        for (i in 0..last) drawCircle(line, 3.5.dp.toPx(), pts[i])
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.filterIndexed { i, _ -> i % 2 == 0 }.forEach { Text(fmt.format(it), color = sky.inkSoft, fontSize = 11.sp) }
    }
}

@Composable
private fun Donut(parts: List<Pair<Int, Color>>, size: Dp) {
    val total = parts.sumOf { it.first }.coerceAtLeast(1)
    Canvas(Modifier.size(size)) {
        val stroke = 14.dp.toPx()
        val inset = stroke / 2
        val arc = Size(this.size.width - stroke, this.size.height - stroke)
        var start = -90f
        parts.forEach { (n, c) ->
            val sweep = 360f * n / total
            if (sweep > 0f) drawArc(c, start, sweep, false, Offset(inset, inset), arc, style = Stroke(stroke))
            start += sweep
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, n: Int) {
    val sky = LocalSky.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Text(label, color = sky.inkSoft, fontSize = 14.sp, modifier = Modifier.width(96.dp))
        Text("$n", color = sky.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/* ================================================================ dialogs */

/** "+": take free juz, and mark juz as finished. Only ever MY juz or free ones. */
@Composable
private fun MarkDialog(group: GroupKhatmah, me: String, ar: Boolean, onDismiss: () -> Unit, onConfirm: (take: List<Int>, finish: List<Int>) -> Unit) {
    val sky = LocalSky.current
    val free = GroupKhatmah.JUZ_RANGE.filter { group.canTake(it) }
    val reading = GroupKhatmah.JUZ_RANGE.filter { group.holder(it)?.let { h -> h.by == me && h.state == JuzState.READING } == true }
    val take = remember { mutableStateListOf<Int>() }
    val finish = remember { mutableStateListOf<Int>() }
    GlassDialog(
        onDismiss = onDismiss,
        title = tr(ar, "Take or mark juz", "حجز الأجزاء وتعليمها"),
        confirmLabel = tr(ar, "Save", "حفظ"), dismissLabel = tr(ar, "Cancel", "إلغاء"),
        onConfirm = { onConfirm(take.toList(), finish.toList()) },
    ) {
        if (reading.isNotEmpty()) {
            Text(tr(ar, "I finished", "أتممتُ"), color = sky.inkSoft, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Chips(reading, finish)
            Spacer(Modifier.height(16.dp))
        }
        Text(tr(ar, "I will read (free juz)", "سأقرأ (الأجزاء المتاحة)"), color = sky.inkSoft, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        if (free.isEmpty()) Text(tr(ar, "Every juz is taken.", "كل الأجزاء محجوزة."), color = sky.ink, fontSize = 15.sp)
        else Chips(free, take)
    }
}

@Composable
private fun Chips(options: List<Int>, selected: MutableList<Int>) {
    val sky = LocalSky.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(6).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { juz ->
                    val on = juz in selected
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(if (on) sky.ink else sky.ink.copy(alpha = 0.07f))
                            .then(if (on) Modifier else Modifier.border(1.dp, sky.ink.copy(alpha = 0.25f), CircleShape))
                            .clickable { if (on) selected.remove(juz) else selected.add(juz) },
                        contentAlignment = Alignment.Center,
                    ) { Text("$juz", color = if (on) onInk() else sky.ink, fontSize = 15.sp) }
                }
            }
        }
    }
}

/* ================================================================ my own khatmah (from reading the muṣḥaf) */

@Composable
fun GroupKhatmahMineScreen(lang: String, juzRead: List<Float>, onBack: () -> Unit, onOpenJuz: (Int) -> Unit) {
    val ar = lang == "ar"
    val sky = LocalSky.current
    val done = juzRead.count { it >= 0.999f }
    val reading = juzRead.count { it > 0f && it < 0.999f }
    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        KhatmahPage(ar, tr(ar, "My khatmah", "ختمتي"), tr(ar, "Your own reading of the muṣḥaf, juz by juz", "قراءتك أنت في المصحف، جزءًا جزءًا"), onBack) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(done, 30, 84.dp, 8.dp, 22.sp)
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text(tr(ar, "Your progress", "تقدّمك"), color = sky.inkSoft, fontSize = 14.sp)
                        Text("\u2066$done / 30\u2069", color = sky.ink, fontSize = 30.sp, fontWeight = FontWeight.Medium)
                        Text(tr(ar, "$reading in progress", "$reading قيد القراءة"), color = sky.inkSoft, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            GlassSectionLabel(tr(ar, "THE 30 JUZ", "الأجزاء الثلاثون"))
            for (row in 0 until 10) {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (col in 0 until 3) {
                        val juz = row * 3 + col + 1
                        MineJuzCard(juz, juzRead.getOrNull(juz - 1) ?: 0f, ar, Modifier.weight(1f).glassEntrance(row * 3 + col)) { onOpenJuz(juz) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tr(ar, "Tap a juz to open it in the muṣḥaf.", "اضغط على جزء لتفتحه في المصحف."), color = sky.inkSoft, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A juz in my own khatmah: same card as the group's, filled by how much of it I have read in the muṣḥaf. */
@Composable
private fun MineJuzCard(juz: Int, progress: Float, ar: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val sky = LocalSky.current
    val full = progress >= 0.999f
    val started = progress > 0f
    val text = if (full) onInk() else sky.ink
    val soft = if (full) onInk().copy(alpha = 0.75f) else sky.inkSoft
    Box(
        modifier.height(104.dp).clip(RoundedCornerShape(22.dp))
            .background(if (full) sky.ink else sky.ink.copy(alpha = 0.07f))
            .then(if (full) Modifier else Modifier.border(if (started) 2.dp else 1.dp, sky.ink.copy(alpha = if (started) 0.85f else 0.14f), RoundedCornerShape(22.dp)))
            .clickable(onClick = onClick),
    ) {
        if (started && !full) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(5.dp).background(sky.ink.copy(alpha = 0.6f)))
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text("$juz", color = soft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(
                    JuzOpening[juz - 1], color = text, fontFamily = MushafFontFamily, fontSize = 20.sp, lineHeight = 30.sp, textAlign = TextAlign.Center, maxLines = 2,
                    style = TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
                )
            }
            Text(if (full) tr(ar, "Finished", "مكتمل") else if (started) "${(progress * 100).toInt()}%" else tr(ar, "Not started", "لم يبدأ"), color = soft, fontSize = 12.sp)
        }
    }
}

/* ================================================================ news (notifications and the banner line) */

internal fun khatmahEnded(context: Context, name: String, ar: Boolean) {
    KhatmahNotify.post(context, name, listOf(tr(ar, "The creator ended this group for everyone", "أنهى صاحب المجموعة الختمة للجميع")), ar)
}

/** A sync brought friends' progress in: tell me (notification) and return the banner line, or null if nothing new. */
internal fun khatmahNews(context: Context, change: KhatmahSync.Change, ar: Boolean, notify: Boolean = true): String? {
    val lines = newsBetween(change.before, change.after, change.me, ar)
    if (lines.isEmpty()) return null
    if (notify) KhatmahNotify.post(context, change.after.name, lines, ar)
    return if (lines.size == 1) lines.first() else lines.first() + (if (ar) " وغيره" else " and more")
}

/** "Ahmad finished juz 1, 2" / "Ahmad took juz 5": what friends did in [after] that is new compared to [before]. */
private fun newsBetween(before: GroupKhatmah?, after: GroupKhatmah, me: String?, ar: Boolean): List<String> {
    val names = after.displayNames()
    val who = { id: String -> names[id] ?: tr(ar, "A friend", "صديق") }
    val finished = GroupKhatmah.JUZ_RANGE.filter { j -> after.holder(j)?.let { it.state == JuzState.DONE && it.by != me } == true && before?.isDone(j) != true }
        .groupBy { after.holder(it)!!.by }
    val took = GroupKhatmah.JUZ_RANGE.filter { j -> after.holder(j)?.let { it.state == JuzState.READING && it.by != me } == true && before?.holder(j)?.by != after.holder(j)!!.by }
        .groupBy { after.holder(it)!!.by }
    val sep = if (ar) "، " else ", "
    val lines = mutableListOf<String>()
    finished.forEach { (by, juz) ->
        val list = juz.sorted().joinToString(sep)
        lines += if (ar) (if (juz.size == 1) "${who(by)} أتمّ الجزء $list" else "${who(by)} أتمّ الأجزاء $list") else "${who(by)} finished juz $list"
    }
    took.forEach { (by, juz) ->
        val list = juz.sorted().joinToString(sep)
        lines += if (ar) (if (juz.size == 1) "${who(by)} حجز الجزء $list" else "${who(by)} حجز الأجزاء $list") else "${who(by)} took juz $list"
    }
    if (after.isComplete && before?.isComplete != true) lines += tr(ar, "The khatmah is complete", "تمّت الختمة")
    return lines
}

/** Posts the news as a notification too (when Emran may notify). */
private object KhatmahNotify {
    private const val CHANNEL = "khatmah_news_v1"
    fun post(context: Context, title: String, lines: List<String>, ar: Boolean) {
        if (lines.isEmpty()) return
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val nm = androidx.core.app.NotificationManagerCompat.from(context)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val ch = android.app.NotificationChannel(CHANNEL, if (ar) "أخبار الختمة الجماعية" else "Group khatmah news", android.app.NotificationManager.IMPORTANCE_DEFAULT)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).createNotificationChannel(ch)
        }
        val style = androidx.core.app.NotificationCompat.InboxStyle().also { st -> lines.forEach { st.addLine(it) } }
        val n = androidx.core.app.NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_emran)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(style)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(title.hashCode(), n) }
    }
}
