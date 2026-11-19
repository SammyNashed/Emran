package io.github.sammynashed.emran.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.sammynashed.emran.R
import io.github.sammynashed.emran.data.khatmah.GroupKhatmah
import io.github.sammynashed.emran.data.khatmah.KhatmahStore
import io.github.sammynashed.emran.data.khatmah.Member
import io.github.sammynashed.emran.ui.design.PaperBars
import io.github.sammynashed.emran.ui.localization.Text
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Group khatmah, drawn as a watercolor garden on cream paper. Every juz is a plant: a seed until someone in
 * the group finishes it, then a flower. The chrome stays quiet (one olive accent, warm neutrals) so the
 * paintings carry the color. These screens keep their own light paper look whatever the sky is doing.
 */

/** Warm neutral ramp + one olive accent. Text roles: [ink], [inkSoft], [inkMuted]. */
private object Garden {
    val paper = Color(0xFFF4EEE2)
    val card = Color(0xFFFBF8F1)
    val bed = Color(0xFFEDE4D2)
    val ink = Color(0xFF2E3526)
    val inkSoft = Color(0xFF66665A)
    val inkMuted = Color(0xFF8F8B7B)
    val hairline = ink.copy(alpha = 0.08f)
    val accent = Color(0xFF5B7744)
    val accentInk = Color(0xFF4A6337) // accent as text on paper (contrast)
    val warn = Color(0xFF9C5440)
}

private val Ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalTextApi::class)
private val Bodoni = FontFamily(
    Font(R.font.bodoni_moda, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.bodoni_moda, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)
private val Amiri = FontFamily(Font(R.font.amiri_regular, FontWeight.Normal), Font(R.font.amiri_bold, FontWeight.Bold))

/** Display face for titles and the big figures: Bodoni Moda for Latin, Amiri for Arabic. */
private fun display(ar: Boolean) = if (ar) Amiri else Bodoni

private val PLANTS = listOf(R.drawable.khatmah_plant_0, R.drawable.khatmah_plant_1, R.drawable.khatmah_plant_2, R.drawable.khatmah_plant_3)

/** The 12 mascots, index = [Member.avatar]. Must stay in step with [Member.AVATAR_COUNT]. */
private val AVATARS = listOf(
    R.drawable.khatmah_avatar_0, R.drawable.khatmah_avatar_1, R.drawable.khatmah_avatar_2, R.drawable.khatmah_avatar_3,
    R.drawable.khatmah_avatar_4, R.drawable.khatmah_avatar_5, R.drawable.khatmah_avatar_6, R.drawable.khatmah_avatar_7,
    R.drawable.khatmah_avatar_8, R.drawable.khatmah_avatar_9, R.drawable.khatmah_avatar_10, R.drawable.khatmah_avatar_11,
)

/** Growth of a whole group for its list thumbnail: seed at 0, then sprout, young plant, flower. */
private fun stageFor(done: Int): Int = when {
    done == 0 -> 0
    done * 3 < GroupKhatmah.JUZ_COUNT -> 1
    done * 3 < GroupKhatmah.JUZ_COUNT * 2 -> 2
    else -> 3
}

private fun copyCode(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("khatmah", code))
}

/* ---------------------------------------------------------------- screens */

/** Groups on this phone. With none yet, the archway welcomes and offers Create / Join. */
@Composable
fun GroupKhatmahListScreen(lang: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ar = lang == "ar"
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    var refresh by remember { mutableStateOf(0) }
    val groups = remember(refresh) { store.groups() }
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    PaperPage {
        if (groups.isEmpty()) {
            Welcome(ar = ar, onBack = onBack, onCreate = { showCreate = true }, onJoin = { showJoin = true })
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // The scene band (gazebo and mosque) across the top; the title sits on the paper under it.
                PaintedHeader(R.drawable.khatmah_garden_bg, height = 232.dp, biasY = 0.1f, onBack = onBack, ar = ar)
                Text(
                    if (ar) "الختمة الجماعية" else "Group khatmah",
                    color = Garden.ink, fontSize = 32.sp, fontFamily = display(ar),
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GardenButton(if (ar) "إنشاء مجموعة" else "Create a group", onClick = { showCreate = true }, modifier = Modifier.weight(1f))
                    GardenButton(if (ar) "انضمام بكود" else "Join with a code", onClick = { showJoin = true }, primary = false, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(32.dp))
                SectionLabel(if (ar) "مجموعاتك" else "Your groups", Modifier.padding(horizontal = 24.dp))
                Spacer(Modifier.height(12.dp))
                Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    groups.forEach { saved ->
                        val g = saved.group
                        GroupRow(name = g.name, done = g.doneCount, members = g.members.size, ar = ar, onClick = { onOpen(g.id) })
                    }
                }
                Spacer(Modifier.height(40.dp))
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }

    if (showCreate) {
        MemberSheet(
            ar = ar, join = false,
            onDismiss = { showCreate = false },
            onSubmit = { groupName, _, myName, avatar ->
                val created = store.createGroup(groupName, myName, avatar, System.currentTimeMillis())
                showCreate = false; refresh++
                onOpen(created.group.id)
                null
            },
        )
    }
    if (showJoin) {
        MemberSheet(
            ar = ar, join = true,
            onDismiss = { showJoin = false },
            onSubmit = { _, code, myName, avatar ->
                store.importCode(code, myName, avatar).fold(
                    onSuccess = { joined -> showJoin = false; refresh++; onOpen(joined.group.id); null },
                    onFailure = { if (ar) "الكود غير صالح أو ناقص. انسخه كاملاً وحاول مجدداً" else "That code is damaged or cut off. Copy it in full and try again" },
                )
            },
        )
    }
}

/** One group: the garden scene, progress, the 30 plants, members and sharing. */
@Composable
fun GroupKhatmahDetailScreen(lang: String, groupId: String, onBack: () -> Unit) {
    val ar = lang == "ar"
    val context = LocalContext.current
    val store = remember { KhatmahStore(context) }
    var saved by remember(groupId) { mutableStateOf(store.load(groupId)) }
    var copied by remember { mutableStateOf(false) }
    var openJuz by remember { mutableStateOf<Int?>(null) }
    var celebrate by remember { mutableStateOf<Int?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }

    val current = saved
    if (current == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }
    val group = current.group
    val names = group.displayNames()
    val isMember = current.myMemberId != null
    fun share() { store.shareCode(groupId)?.let { copyCode(context, it); copied = true } }

    PaperPage {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // Title on the sky, the gazebo and mosque below it, and the progress card resting on the grass.
            PaintedHeader(
                R.drawable.khatmah_garden_bg, height = 440.dp, biasY = -0.3f, onBack = onBack, ar = ar,
                trailing = { MemberStack(group.members.values.toList()) },
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        group.name, color = Garden.ink, fontSize = 32.sp, fontFamily = display(ar),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Image(painterResource(R.drawable.khatmah_divider), null, Modifier.width(112.dp), contentScale = ContentScale.Fit)
                }
            }

            Column(Modifier.offset(y = (-72).dp).padding(horizontal = 24.dp)) {
                // Progress: the ring and the one number that matters.
                PaperCard {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(group.doneCount, GroupKhatmah.JUZ_COUNT, ar, 88.dp)
                        Spacer(Modifier.width(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (ar) "تقدّم المجموعة" else "Group progress", color = Garden.inkSoft, fontSize = 14.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("${group.doneCount} / ${GroupKhatmah.JUZ_COUNT}", color = Garden.ink, fontSize = 32.sp, fontFamily = display(ar))
                            Text(
                                when {
                                    group.isComplete -> if (ar) "اكتملت الختمة بحمد الله" else "Khatmah complete, alhamdulillah"
                                    ar -> "بقي ${GroupKhatmah.JUZ_COUNT - group.doneCount} جزءاً"
                                    else -> "${GroupKhatmah.JUZ_COUNT - group.doneCount} juz left"
                                },
                                color = Garden.inkSoft, fontSize = 14.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(32.dp))
                SectionLabel(if (ar) "الحديقة" else "Garden")
                Spacer(Modifier.height(12.dp))
                GardenBed(group, onPick = { openJuz = it })

                Spacer(Modifier.height(32.dp))
                SectionLabel(if (ar) "الأعضاء (${group.members.size})" else "Members (${group.members.size})")
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    group.members.values.sortedByDescending { group.doneBy(it.id) }.forEach { m ->
                        MemberTile(m, names[m.id] ?: m.name, group.doneBy(m.id), m.id == current.myMemberId, ar)
                    }
                }

                Spacer(Modifier.height(32.dp))
                PaperCard {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (ar) "شارك الحديقة" else "Share the garden", color = Garden.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (copied) (if (ar) "تم نسخ الكود، أرسله لمجموعتك" else "Code copied, send it to your group")
                                else (if (ar) "يحمل الكود آخر تقدّم للجميع" else "The code carries the latest progress"),
                                color = Garden.inkSoft, fontSize = 14.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        GardenIconButton(
                            if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                            if (ar) "نسخ الكود" else "Copy code", filled = true, onClick = { share() },
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    if (ar) "مغادرة المجموعة" else "Leave this group",
                    color = Garden.warn, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp))
                        .clickable { confirmLeave = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                )
                Spacer(Modifier.height(24.dp))
                Spacer(Modifier.navigationBarsPadding())
            }
        }

        openJuz?.let { juz ->
            JuzSheet(
                juz = juz, group = group, names = names, ar = ar, canEdit = isMember,
                onDismiss = { openJuz = null },
                onSet = { done ->
                    store.setJuz(groupId, juz, done, System.currentTimeMillis())
                    saved = store.load(groupId); copied = false; openJuz = null
                    if (done) celebrate = juz
                },
            )
        }

        AnimatedVisibility(visible = celebrate != null, enter = fadeIn(tween(240, easing = Ease)), exit = fadeOut(tween(180, easing = Ease))) {
            val juz = celebrate ?: 0
            Celebration(
                juz = juz, complete = group.isComplete, ar = ar, copied = copied,
                onShare = { share() }, onClose = { celebrate = null },
            )
        }
    }

    if (confirmLeave) {
        ConfirmSheet(
            ar = ar,
            title = if (ar) "مغادرة «${group.name}»؟" else "Leave “${group.name}”?",
            body = if (ar) "تُحذف المجموعة من هذا الهاتف فقط، ويبقى تقدّمها عند أصدقائك. يمكنك العودة بلصق الكود من جديد." else "It is removed from this phone only. Your friends keep their garden, and you can come back by pasting the code again.",
            confirm = if (ar) "مغادرة" else "Leave",
            cancel = if (ar) "إلغاء" else "Cancel",
            onConfirm = { store.delete(groupId); confirmLeave = false; onBack() },
            onDismiss = { confirmLeave = false },
        )
    }
}

/* ---------------------------------------------------------------- page pieces */

/** Cream page that keeps dark status-bar icons while it is open. */
@Composable
private fun PaperPage(content: @Composable () -> Unit) {
    DisposableEffect(Unit) {
        PaperBars.requests++
        onDispose { PaperBars.requests-- }
    }
    Box(Modifier.fillMaxSize().background(Garden.paper)) { content() }
}

/**
 * A painting across the top that fades into the paper, with a back button over it. [biasY] picks which band of a
 * tall painting shows (-1 top, 1 bottom). An optional [title] sits on the sky, just under the back button.
 */
@Composable
private fun PaintedHeader(
    image: Int, height: Dp, biasY: Float, onBack: () -> Unit, ar: Boolean,
    trailing: @Composable () -> Unit = {},
    title: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().height(height)) {
        Image(
            painterResource(image), null, Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, biasY),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.62f to Garden.paper.copy(alpha = 0f), 0.86f to Garden.paper.copy(alpha = 0.7f), 1f to Garden.paper),
            ),
        )
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GardenIconButton(Icons.AutoMirrored.Filled.ArrowBack, if (ar) "رجوع" else "Back", onClick = onBack)
                Spacer(Modifier.weight(1f))
                trailing()
            }
            if (title != null) {
                Spacer(Modifier.height(12.dp))
                title()
            }
        }
    }
}

@Composable
private fun Welcome(ar: Boolean, onBack: () -> Unit, onCreate: () -> Unit, onJoin: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth()) {
            Image(
                painterResource(R.drawable.khatmah_welcome_bg), null,
                Modifier.fillMaxWidth().aspectRatio(1024f / 1180f), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0.6f to Garden.paper.copy(alpha = 0f), 1f to Garden.paper),
                ),
            )
            Row(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                GardenIconButton(Icons.AutoMirrored.Filled.ArrowBack, if (ar) "رجوع" else "Back", onClick = onBack)
            }
        }
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(
                if (ar) "اختموا القرآن معاً" else "Finish the Qur'an together",
                color = Garden.ink, fontSize = 34.sp, lineHeight = 42.sp, fontFamily = display(ar),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (ar) "يقرأ كل صديق جزءاً، وتكبر حديقتكم مع كل جزء يُختم." else "Each friend reads a juz, and your garden grows with every one finished.",
                color = Garden.inkSoft, fontSize = 16.sp, lineHeight = 24.sp,
            )
            Spacer(Modifier.height(32.dp))
            GardenButton(if (ar) "إنشاء مجموعة" else "Create a group", onClick = onCreate, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            GardenButton(if (ar) "انضمام بكود" else "Join with a code", onClick = onJoin, primary = false, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun GroupRow(name: String, done: Int, members: Int, ar: Boolean, onClick: () -> Unit) {
    PaperCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Garden.bed), contentAlignment = Alignment.Center) {
                Image(painterResource(PLANTS[stageFor(done)]), null, Modifier.size(48.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = Garden.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (ar) "$members أعضاء · $done من 30 جزءاً" else "$members members · $done of 30 juz",
                    color = Garden.inkSoft, fontSize = 14.sp,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Garden.inkMuted, modifier = Modifier.size(24.dp))
        }
    }
}

/** The 30 juz as plants in a soil bed, five to a row. A seed until finished, then a flower. */
@Composable
private fun GardenBed(group: GroupKhatmah, onPick: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Garden.bed).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        (1..GroupKhatmah.JUZ_COUNT).chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { juz -> PlantCell(juz, group.isDone(juz), Modifier.weight(1f)) { onPick(juz) } }
            }
        }
    }
}

@Composable
private fun PlantCell(juz: Int, done: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(140, easing = Ease), label = "plant")
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(if (done) PLANTS[3] else PLANTS[0]), null,
            Modifier.size(56.dp).scale(scale),
        )
        Text(
            juz.toString(), color = if (done) Garden.accentInk else Garden.inkMuted, fontSize = 13.sp,
            fontWeight = if (done) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun MemberTile(member: Member, label: String, count: Int, isMe: Boolean, ar: Boolean) {
    Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Mascot(member.avatar, 60.dp, ring = isMe)
        Spacer(Modifier.height(8.dp))
        Text(
            if (isMe) (if (ar) "أنت" else "You") else label,
            color = Garden.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(if (ar) "$count جزء" else "$count juz", color = Garden.inkSoft, fontSize = 13.sp)
    }
}

/** Up to three faces overlapping, then a count. */
@Composable
private fun MemberStack(members: List<Member>) {
    if (members.isEmpty()) return
    // Negative spacing overlaps the faces and follows the layout direction, so Arabic overlaps the right way.
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
        members.take(3).forEach { m -> Mascot(m.avatar, 40.dp, ring = true, ringColor = Garden.card) }
        if (members.size > 3) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Garden.card).border(2.dp, Garden.card, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("+${members.size - 3}", color = Garden.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun Mascot(avatar: Int, size: Dp, ring: Boolean = false, ringColor: Color = Garden.accent) {
    Image(
        painterResource(AVATARS[avatar.coerceIn(0, AVATARS.lastIndex)]), null,
        Modifier.size(size).clip(CircleShape).then(if (ring) Modifier.border(2.dp, ringColor, CircleShape) else Modifier),
    )
}

@Composable
private fun ProgressRing(done: Int, total: Int, ar: Boolean, size: Dp) {
    val frac by animateFloatAsState(done.toFloat() / total.coerceAtLeast(1), tween(600, easing = Ease), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(Garden.ink.copy(alpha = 0.08f), -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            if (frac > 0f) drawArc(Garden.accent, -90f, 360f * frac, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("${100 * done / total.coerceAtLeast(1)}%", color = Garden.ink, fontSize = 20.sp, fontFamily = display(ar))
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Garden.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = modifier)
}

@Composable
private fun PaperCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).then(modifier)
            .background(Garden.card).border(1.dp, Garden.hairline, RoundedCornerShape(20.dp)),
    ) { content() }
}

@Composable
private fun GardenButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, icon: ImageVector? = null) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(140, easing = Ease), label = "btn")
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier.scale(scale).height(56.dp).clip(shape)
            .background(if (!primary) Color.Transparent else if (enabled) Garden.accent else Garden.ink.copy(alpha = 0.12f))
            .then(if (!primary) Modifier.border(1.dp, Garden.ink.copy(alpha = 0.18f), shape) else Modifier)
            .clickable(enabled = enabled, interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (!primary) Garden.ink else if (enabled) Color.White else Garden.inkMuted
        if (icon != null) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label, color = tint, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GardenIconButton(icon: ImageVector, description: String, onClick: () -> Unit, filled: Boolean = false) {
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .background(if (filled) Garden.accent else Garden.card.copy(alpha = 0.92f))
            .then(if (filled) Modifier else Modifier.border(1.dp, Garden.hairline, CircleShape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (filled) Color.White else Garden.ink, modifier = Modifier.size(22.dp))
    }
}

/* ---------------------------------------------------------------- sheets */

/** A paper sheet rising from the bottom edge. Tapping outside or Back closes it. */
@Composable
private fun PaperSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Garden.paper)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 24.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(Garden.ink.copy(alpha = 0.16f)))
                Spacer(Modifier.height(20.dp))
                content()
            }
        }
    }
}

/** Tap on a plant: what this juz is, who finished it and when, and the one action. */
@Composable
private fun JuzSheet(juz: Int, group: GroupKhatmah, names: Map<String, String>, ar: Boolean, canEdit: Boolean, onDismiss: () -> Unit, onSet: (Boolean) -> Unit) {
    val mark = group.marks[juz]
    val done = mark?.done == true
    PaperSheet(onDismiss) {
        Text(if (ar) "الجزء $juz" else "Juz $juz", color = Garden.ink, fontSize = 30.sp, fontFamily = display(ar), modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
        Image(
            painterResource(if (done) R.drawable.khatmah_flower else R.drawable.khatmah_seedling), null,
            Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(16.dp))
        val status = if (done && mark != null) {
            val who = names[mark.by] ?: (if (ar) "عضو" else "a member")
            val day = DateTimeFormatter.ofPattern("d MMM", Locale(if (ar) "ar" else "en"))
                .format(Instant.ofEpochMilli(mark.at).atZone(ZoneId.systemDefault()))
            if (ar) "ختمه $who · $day" else "Finished by $who · $day"
        } else if (ar) "لم يُقرأ بعد" else "Not read yet"
        Text(
            status, color = if (done) Garden.accentInk else Garden.inkSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(CircleShape)
                .background(if (done) Garden.accent.copy(alpha = 0.12f) else Garden.ink.copy(alpha = 0.06f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
        if (canEdit) {
            if (done) {
                GardenButton(if (ar) "لم يكتمل بعد" else "Mark as not finished", onClick = { onSet(false) }, primary = false, modifier = Modifier.fillMaxWidth())
            } else {
                GardenButton(if (ar) "ختمت هذا الجزء" else "Mark as finished", onClick = { onSet(true) }, icon = Icons.Filled.Check, modifier = Modifier.fillMaxWidth())
            }
        } else {
            Text(
                if (ar) "انضم إلى المجموعة لتحدّد الأجزاء" else "Join the group to mark juz",
                color = Garden.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Create (group name + me) or join (code + me). Name and mascot are required in both. */
@Composable
private fun MemberSheet(ar: Boolean, join: Boolean, onDismiss: () -> Unit, onSubmit: (groupName: String, code: String, myName: String, avatar: Int) -> String?) {
    var groupName by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var myName by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val ready = (if (join) code.isNotBlank() else groupName.isNotBlank()) && myName.isNotBlank() && avatar != null
    PaperSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                if (join) (if (ar) "انضمام إلى مجموعة" else "Join a group") else (if (ar) "مجموعة جديدة" else "New group"),
                color = Garden.ink, fontSize = 28.sp, fontFamily = display(ar),
            )
            Spacer(Modifier.height(20.dp))
            if (join) GardenField(code, { code = it; error = null }, if (ar) "الكود" else "Code", singleLine = false)
            else GardenField(groupName, { groupName = it }, if (ar) "اسم المجموعة" else "Group name")
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Garden.warn, fontSize = 14.sp)
            }
            Spacer(Modifier.height(12.dp))
            GardenField(myName, { myName = it }, if (ar) "اسمك" else "Your name")
            Spacer(Modifier.height(20.dp))
            Text(if (ar) "اختر رفيقك" else "Pick your companion", color = Garden.inkSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            MascotPicker(selected = avatar, onPick = { avatar = it })
            Spacer(Modifier.height(24.dp))
            GardenButton(
                if (join) (if (ar) "انضمام" else "Join") else (if (ar) "إنشاء" else "Create"),
                onClick = { error = onSubmit(groupName.trim(), code.trim(), myName.trim(), avatar ?: 0) },
                enabled = ready, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MascotPicker(selected: Int?, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        (0 until Member.AVATAR_COUNT).chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { i ->
                    val on = selected == i
                    Box(
                        Modifier.size(52.dp).clip(CircleShape)
                            .border(if (on) 3.dp else 0.dp, if (on) Garden.accent else Color.Transparent, CircleShape)
                            .clickable { onPick(i) }.padding(if (on) 5.dp else 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(AVATARS[i]), null, Modifier.fillMaxSize().clip(CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun GardenField(value: String, onChange: (String) -> Unit, label: String, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = singleLine, maxLines = if (singleLine) 1 else 4,
        label = { Text(label) },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Garden.ink, unfocusedTextColor = Garden.ink,
            focusedContainerColor = Garden.card, unfocusedContainerColor = Garden.card,
            focusedBorderColor = Garden.accent, unfocusedBorderColor = Garden.ink.copy(alpha = 0.16f),
            focusedLabelColor = Garden.accentInk, unfocusedLabelColor = Garden.inkSoft,
            cursorColor = Garden.accent,
        ),
    )
}

@Composable
private fun ConfirmSheet(ar: Boolean, title: String, body: String, confirm: String, cancel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    PaperSheet(onDismiss) {
        Text(title, color = Garden.ink, fontSize = 24.sp, fontFamily = display(ar))
        Spacer(Modifier.height(12.dp))
        Text(body, color = Garden.inkSoft, fontSize = 16.sp, lineHeight = 24.sp)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GardenButton(cancel, onClick = onDismiss, primary = false, modifier = Modifier.weight(1f))
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(Garden.warn).clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) { Text(confirm, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

/** A juz was just finished: the flower opens, a du'a, and the way to share the new garden. */
@Composable
private fun Celebration(juz: Int, complete: Boolean, ar: Boolean, copied: Boolean, onShare: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Garden.paper)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Image(painterResource(R.drawable.khatmah_corner_bl), null, Modifier.weight(1f), contentScale = ContentScale.FillWidth, alignment = Alignment.BottomStart)
            Spacer(Modifier.width(48.dp))
            Image(painterResource(R.drawable.khatmah_corner_br), null, Modifier.weight(1f), contentScale = ContentScale.FillWidth, alignment = Alignment.BottomEnd)
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.6f))
            Image(painterResource(R.drawable.khatmah_flower), null, Modifier.size(260.dp))
            Spacer(Modifier.height(16.dp))
            Text(
                if (complete) (if (ar) "اكتملت الختمة" else "Khatmah complete")
                else (if (ar) "ختمت الجزء $juz" else "Juz $juz finished"),
                color = Garden.ink, fontSize = 34.sp, fontFamily = display(ar), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (complete) (if (ar) "تقبّل الله منكم جميعاً" else "May Allah accept it from all of you")
                else (if (ar) "تقبّل الله منك" else "May Allah accept it from you"),
                color = Garden.inkSoft, fontSize = 17.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            GardenButton(
                if (copied) (if (ar) "تم نسخ الكود" else "Code copied") else (if (ar) "شارك الحديقة" else "Share the garden"),
                onClick = onShare, icon = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (ar) "متابعة" else "Continue", color = Garden.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClose).padding(horizontal = 20.dp, vertical = 14.dp),
            )
            Spacer(Modifier.weight(1f))
        }
    }
}
