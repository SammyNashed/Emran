package io.github.sammynashed.emran.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.data.khatmah.GroupKhatmah
import io.github.sammynashed.emran.data.khatmah.KhatmahStore
import io.github.sammynashed.emran.data.khatmah.Member
import io.github.sammynashed.emran.ui.design.GlassButton
import io.github.sammynashed.emran.ui.design.GlassDialog
import io.github.sammynashed.emran.ui.design.GlassPanel
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.Radius
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.Space

/** Soft palette for the 12 built-in avatars. Index = [Member.avatar]. Must stay in step with [Member.AVATAR_COUNT]. */
private val AVATAR_COLORS: List<Color> = listOf(
    Color(0xFF7A9E7E), Color(0xFFB9896B), Color(0xFFD8A7A0), Color(0xFF9DB58B),
    Color(0xFFC9A96E), Color(0xFF6F8FAF), Color(0xFFA58BB8), Color(0xFFD9C27A),
    Color(0xFF5E8C7A), Color(0xFFC47F5A), Color(0xFF8FA8B8), Color(0xFFB8C9A3),
)

/** Plant placeholders until the ChatGPT sprites arrive: a filled bloom for done, an outlined seed for not yet. */
private val BLOOM = Color(0xFF6E8F5A)
private val SEED = Color(0xFFB7A98F)

/** Groups saved on this phone. Create one, or join one by pasting a friend's code. */
@Composable
fun GroupKhatmahListScreen(lang: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ar = lang == "ar"
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    val sky = LocalSky.current
    var refresh by remember { mutableStateOf(0) }
    val groups = remember(refresh) { store.groups() }
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        ScreenHeader(title = if (ar) "ختمة جماعية" else "Group khatmah", onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(Space.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.fillMaxWidth()) {
                GlassButton(
                    label = if (ar) "إنشاء مجموعة" else "Create group",
                    onClick = { showCreate = true },
                    filled = true,
                    modifier = Modifier.weight(1f),
                )
                GlassButton(
                    label = if (ar) "انضمام بالكود" else "Join with code",
                    onClick = { showJoin = true },
                    filled = false,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(Space.xl))
            if (groups.isEmpty()) {
                Text(
                    text = if (ar) "لا توجد مجموعات بعد. أنشئ واحدة وأرسل الكود لأصدقائك." else "No groups yet. Create one and send the code to your friends.",
                    color = sky.inkSoft,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(Space.lg),
                )
            }
            groups.forEach { saved ->
                GroupCard(
                    name = saved.group.name,
                    done = saved.group.doneCount,
                    members = saved.group.members.size,
                    ar = ar,
                    onClick = { onOpen(saved.group.id) },
                )
                Spacer(Modifier.height(Space.md))
            }
        }
    }

    if (showCreate) {
        CreateGroupDialog(
            ar = ar,
            onDismiss = { showCreate = false },
            onCreate = { groupName, myName, avatar ->
                val created = store.createGroup(groupName, myName, avatar, System.currentTimeMillis())
                showCreate = false
                refresh++
                onOpen(created.group.id)
            },
        )
    }
    if (showJoin) {
        JoinGroupDialog(
            ar = ar,
            onDismiss = { showJoin = false },
            onJoin = { code, myName, avatar ->
                store.importCode(code, myName, avatar).fold(
                    onSuccess = { joined ->
                        showJoin = false
                        refresh++
                        onOpen(joined.group.id)
                        null
                    },
                    onFailure = { e -> e.message ?: (if (ar) "الكود غير صالح" else "That code isn't valid") },
                )
            },
        )
    }
}

@Composable
private fun GroupCard(name: String, done: Int, members: Int, ar: Boolean, onClick: () -> Unit) {
    val sky = LocalSky.current
    GlassPanel(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        cornerRadius = Radius.row,
    ) {
        Column(Modifier.padding(Space.lg)) {
            Text(name, color = sky.ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(Space.xs))
            Text(
                text = if (ar) "$done من 30 جزءاً · $members أعضاء" else "$done of 30 juz · $members members",
                color = sky.inkSoft,
                fontSize = 14.sp,
            )
        }
    }
}

/** One group: progress, the 30 juz to tick, the members, and the code to copy. */
@Composable
fun GroupKhatmahDetailScreen(lang: String, groupId: String, onBack: () -> Unit) {
    val ar = lang == "ar"
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    val sky = LocalSky.current
    var saved by remember(groupId) { mutableStateOf(store.load(groupId)) }
    var copied by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val current = saved
    if (current == null) {
        // Group was deleted or is unreadable: back out instead of showing a broken screen.
        LaunchedBack(onBack)
        return
    }
    val group = current.group
    val names = group.displayNames()

    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        ScreenHeader(title = group.name, onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(Space.lg))
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
                Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(done = group.doneCount, total = GroupKhatmah.JUZ_COUNT, color = BLOOM, size = 96.dp)
                    Spacer(Modifier.size(Space.lg))
                    Column {
                        Text(
                            text = "${group.doneCount} / ${GroupKhatmah.JUZ_COUNT}",
                            color = sky.ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = when {
                                group.isComplete && ar -> "اكتملت الختمة بحمد الله"
                                group.isComplete -> "Khatmah complete, alhamdulillah"
                                ar -> "تابعوا القراءة معاً"
                                else -> "Keep reading together"
                            },
                            color = sky.inkSoft,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Space.xl))
            Text(
                text = if (ar) "الأجزاء" else "Juz",
                color = sky.inkSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(Space.sm))
            JuzGrid(
                group = group,
                onToggle = { juz ->
                    val now = System.currentTimeMillis()
                    val next = store.setJuz(groupId, juz, done = !group.isDone(juz), now = now)
                    if (next != null) saved = store.load(groupId) ?: next
                },
                enabled = current.myMemberId != null,
            )
            if (current.myMemberId == null) {
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = if (ar) "أنت تنظر إلى هذه المجموعة دون أن تكون عضواً فيها." else "You're viewing this group without being a member.",
                    color = sky.inkSoft,
                    fontSize = 13.sp,
                )
            }

            Spacer(Modifier.height(Space.xl))
            Text(
                text = if (ar) "الأعضاء (${group.members.size})" else "Members (${group.members.size})",
                color = sky.inkSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(Space.sm))
            group.members.values
                .sortedByDescending { group.doneBy(it.id) }
                .forEach { m ->
                    MemberRow(
                        member = m,
                        label = names[m.id] ?: m.name,
                        count = group.doneBy(m.id),
                        isMe = m.id == current.myMemberId,
                        ar = ar,
                    )
                    Spacer(Modifier.height(Space.sm))
                }

            Spacer(Modifier.height(Space.xl))
            GlassButton(
                label = when {
                    copied && ar -> "تم نسخ الكود"
                    copied -> "Code copied"
                    ar -> "نسخ الكود لإرساله"
                    else -> "Copy code to share"
                },
                onClick = {
                    val code = store.shareCode(groupId)
                    if (code != null) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("khatmah", code))
                        copied = true
                    }
                },
                filled = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.md))
            GlassButton(
                label = if (ar) "مغادرة وحذف المجموعة من هذا الهاتف" else "Leave and delete from this phone",
                onClick = { confirmLeave = true },
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (confirmLeave) {
        GlassDialog(
            onDismiss = { confirmLeave = false },
            title = if (ar) "حذف المجموعة من هذا الهاتف؟" else "Delete this group from this phone?",
            subtitle = if (ar) "سيبقى الكود عند أصدقائك. لن تستطيع استعادة المجموعة إلا بلصق الكود مجدداً." else "Your friends keep their copy. You can only get it back by pasting the code again.",
            confirmLabel = if (ar) "حذف" else "Delete",
            onConfirm = {
                store.delete(groupId)
                confirmLeave = false
                onBack()
            },
            dismissLabel = if (ar) "إلغاء" else "Cancel",
        ) {}
    }
}

@Composable
private fun LaunchedBack(onBack: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
}

@Composable
private fun ProgressRing(done: Int, total: Int, color: Color, size: androidx.compose.ui.unit.Dp) {
    val sky = LocalSky.current
    val track = sky.ink.copy(alpha = 0.12f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            val sweep = 360f * (done.toFloat() / total.coerceAtLeast(1))
            drawArc(color, startAngle = -90f, sweepAngle = sweep, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
        }
        Text("${(100 * done / total.coerceAtLeast(1))}%", color = sky.ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/** 30 juz in 5 columns of 6. Tap to tick or untick. */
@Composable
private fun JuzGrid(group: GroupKhatmah, onToggle: (Int) -> Unit, enabled: Boolean) {
    val sky = LocalSky.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        (1..GroupKhatmah.JUZ_COUNT).chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                row.forEach { juz ->
                    val done = group.isDone(juz)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .background(
                                color = if (done) BLOOM.copy(alpha = 0.22f) else sky.ink.copy(alpha = 0.05f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.control),
                            )
                            .clickable(enabled = enabled) { onToggle(juz) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(22.dp)) {
                            if (done) drawCircle(BLOOM)
                            else drawCircle(SEED, style = Stroke(2.dp.toPx()))
                        }
                        Text(
                            text = juz.toString(),
                            color = sky.ink,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 40.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberRow(member: Member, label: String, count: Int, isMe: Boolean, ar: Boolean) {
    val sky = LocalSky.current
    GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = Radius.row) {
        Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(member.avatar, label, size = 40.dp)
            Spacer(Modifier.size(Space.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isMe) (if (ar) "$label (أنت)" else "$label (you)") else label,
                    color = sky.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = if (ar) "$count جزء" else "$count juz",
                color = sky.inkSoft,
                fontSize = 14.sp,
            )
        }
    }
}

/** Colored circle with the name's first letter. Stands in for the avatar set until illustrations exist. */
@Composable
fun AvatarCircle(avatar: Int, name: String, size: androidx.compose.ui.unit.Dp) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
    Box(
        modifier = Modifier
            .size(size)
            .background(AVATAR_COLORS[avatar.coerceIn(0, AVATAR_COLORS.lastIndex)], CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Medium)
    }
}

/** Avatar picker: 12 circles in a 6x2 grid. [selected] is highlighted. */
@Composable
fun AvatarPicker(selected: Int?, onPick: (Int) -> Unit) {
    val sky = LocalSky.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        (0 until Member.AVATAR_COUNT).chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                row.forEach { i ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                color = if (selected == i) sky.ink.copy(alpha = 0.12f) else Color.Transparent,
                                shape = CircleShape,
                            )
                            .clickable { onPick(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(AVATAR_COLORS[i], CircleShape),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateGroupDialog(ar: Boolean, onDismiss: () -> Unit, onCreate: (String, String, Int) -> Unit) {
    var groupName by remember { mutableStateOf("") }
    var myName by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<Int?>(null) }
    val canCreate = groupName.isNotBlank() && myName.isNotBlank() && avatar != null
    GlassDialog(
        onDismiss = onDismiss,
        title = if (ar) "مجموعة جديدة" else "New group",
        subtitle = if (ar) "الاسم والصورة الرمزية يظهران لأصدقائك في المجموعة." else "Your name and avatar are what your friends see in the group.",
        confirmLabel = if (ar) "إنشاء" else "Create",
        onConfirm = if (canCreate) ({ onCreate(groupName, myName, avatar!!) }) else null,
        dismissLabel = if (ar) "إلغاء" else "Cancel",
    ) {
        KhatmahField(groupName, { groupName = it }, if (ar) "اسم المجموعة" else "Group name")
        Spacer(Modifier.height(Space.sm))
        KhatmahField(myName, { myName = it }, if (ar) "اسمك" else "Your name")
        Spacer(Modifier.height(Space.sm))
        AvatarPicker(selected = avatar, onPick = { avatar = it })
    }
}

@Composable
private fun JoinGroupDialog(ar: Boolean, onDismiss: () -> Unit, onJoin: (String, String, Int) -> String?) {
    var code by remember { mutableStateOf("") }
    var myName by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val canJoin = code.isNotBlank() && myName.isNotBlank() && avatar != null
    GlassDialog(
        onDismiss = onDismiss,
        title = if (ar) "انضمام إلى مجموعة" else "Join a group",
        subtitle = error ?: (if (ar) "الصق الكود الذي أرسله لك صديقك." else "Paste the code your friend sent you."),
        confirmLabel = if (ar) "انضمام" else "Join",
        onConfirm = if (canJoin) ({ error = onJoin(code, myName, avatar!!) }) else null,
        dismissLabel = if (ar) "إلغاء" else "Cancel",
    ) {
        KhatmahField(code, { code = it }, if (ar) "الكود" else "Code", singleLine = false)
        Spacer(Modifier.height(Space.sm))
        KhatmahField(myName, { myName = it }, if (ar) "اسمك" else "Your name")
        Spacer(Modifier.height(Space.sm))
        AvatarPicker(selected = avatar, onPick = { avatar = it })
    }
}

@Composable
private fun KhatmahField(value: String, onChange: (String) -> Unit, label: String, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.colors(),
    )
}
