package io.github.sammynashed.emran.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.composed
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

import io.github.sammynashed.emran.ui.localization.Text

/** A soft spring on press, the way iOS controls give under a finger. */
@Composable
private fun rememberPress(): Pair<MutableInteractionSource, Float> {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "press",
    )
    return source to scale
}

/**
 * Rows rise into place one after another when a screen appears: a short spring, 55 ms
 * apart, so the page assembles itself instead of snapping in.
 */
fun Modifier.glassEntrance(index: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 32L)
        progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f))
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 16.dp.toPx()
        val sc = 0.975f + 0.025f * p
        scaleX = sc; scaleY = sc
    }
}

/** A plain list row: icon, title (and an optional quieter line), chevron. A 64 dp target; lists put hairlines between them. */
@Composable
fun GlassRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Position in the staggered entrance; null for no entrance animation. */
    enterIndex: Int? = null,
) {
    val sky = LocalSky.current
    Row(
        modifier
            .then(if (enterIndex != null) Modifier.glassEntrance(enterIndex) else Modifier)
            .fillMaxWidth()
            .pressRow(onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = RowInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = sky.ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = sky.ink, fontSize = 18.sp)
            if (subtitle != null) Text(subtitle, color = sky.inkSoft, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = sky.inkSoft, modifier = Modifier.size(22.dp))
    }
}

/** Rows reach almost to the page's own margin, so their text lines up with the title above them. */
internal val RowInset = 4.dp

/** Tap feedback for a row with no box around it: a soft wash that comes and goes under the finger. */
fun Modifier.pressRow(onClick: (() -> Unit)?, corner: androidx.compose.ui.unit.Dp = 14.dp): Modifier = composed {
    val ink = LocalSky.current.ink
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val wash by animateFloatAsState(if (pressed) 0.10f else 0f, tween(if (pressed) 60 else 220), label = "wash")
    this.clip(RoundedCornerShape(corner))
        .drawBehind { if (wash > 0f) drawRect(ink.copy(alpha = wash)) }
        .then(
            if (onClick != null) Modifier.clickable(interactionSource = source, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            } else Modifier,
        )
}

/** The one button a page is about: solid white with the ground's colour as ink. */
@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val (source, scale) = rememberPress()
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(Color.White)
            .clickable(interactionSource = source, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = sky.onWhite, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, color = sky.onWhite, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Back: just the arrow, with a full-size target around it. */
@Composable
fun GlassBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val ar = io.github.sammynashed.emran.ui.localization.LocalAppLanguage.current == "ar"
    GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, if (ar) "رجوع" else "Back", onBack, modifier)
}

/** One icon you can press: header actions (search, saved, share). */
@Composable
fun GlassIconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(Target.min).pressRow(onClick, corner = Target.min / 2), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = contentDescription, tint = LocalSky.current.ink, modifier = Modifier.size(24.dp))
    }
}

/**
 * Back button + a large calm title (and an optional quieter line under it); the top of every
 * inner screen. [actions] sit on the far side, e.g. a search button.
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val sky = LocalSky.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Space.sm, bottom = Space.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The arrow itself lines up with the page's margin; its target reaches past it.
        GlassBackButton(onBack, Modifier.offset(x = (-12).dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, color = sky.ink, fontSize = 30.sp, lineHeight = if (io.github.sammynashed.emran.ui.localization.LocalAppLanguage.current == "ar") 42.sp else 35.sp, fontWeight = FontWeight.Normal,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.quietStars(),
            )
            if (subtitle != null) Text(subtitle, color = sky.inkSoft, fontSize = 15.sp, lineHeight = 21.sp, maxLines = 3, modifier = Modifier.quietStars())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

// ---------------------------------------------------------------------------------------
// Settings building blocks: a grouped list, an inline switch, and square tiles.
// ---------------------------------------------------------------------------------------

/** A quiet label above a group of rows. */
@Composable
fun GlassSectionLabel(text: String, modifier: Modifier = Modifier) {
    val sky = LocalSky.current
    Text(
        text,
        // The icon's lamp orange, softened: a group is announced, not shouted.
        color = lerp(Brand.lampOrange, sky.ink, 0.25f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(start = RowInset, top = 22.dp, bottom = 2.dp),
    )
}

/** Several rows that belong together, straight on the ground. */
@Composable
fun GlassGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) { content() }
}

/** A hairline between two rows of a [GlassGroup]. */
@Composable
fun GlassDivider() {
    val sky = LocalSky.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = RowInset)
            .height(1.dp)
            .background(sky.ink.copy(alpha = 0.09f)),
    )
}

/**
 * A row of a [GlassGroup]: a title, a value on the far side, and either a
 * chevron or whatever [trailing] draws. The row brightens under a finger.
 */
@Composable
fun SettingsRow(
    /** Kept so callers read clearly; rows are plain lines now, like the More page, so it is not drawn. */
    @Suppress("UNUSED_PARAMETER") icon: ImageVector,
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    value: String? = null,
    chevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    minHeight: androidx.compose.ui.unit.Dp = 56.dp,
) {
    val sky = LocalSky.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressRow(onClick)
            .heightIn(min = maxOf(minHeight, 56.dp))
            .padding(horizontal = RowInset, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The title takes the room that is left, so a wide switch beside it can never squeeze it
        // against the edge; a long title ends in "…" rather than pushing the controls off.
        Text(
            title,
            color = sky.ink,
            fontSize = 17.sp,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        )
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                value,
                color = sky.inkSoft,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.widthIn(max = 170.dp),
            )
        }
        if (trailing != null) trailing()
        else if (chevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = sky.inkSoft,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * A roomy row for Help and About: an icon, a title and one quiet line saying what it does,
 * so nobody has to guess what a tap will open. [accent] colours the icon only; text stays on the sky's ink.
 */
@Composable
fun RichRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val sky = LocalSky.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressRow(onClick)
            .heightIn(min = 68.dp)
            .padding(horizontal = RowInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = accent ?: sky.ink.copy(alpha = 0.85f), modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = sky.ink, fontSize = 17.sp, maxLines = 1)
            if (subtitle != null) Text(subtitle, color = sky.inkSoft, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2)
        }
        if (trailing != null) trailing()
        else if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = sky.inkSoft, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * An inline choice between a few options. The selected one sits in a white pill, exactly one option wide, that slides
 * (with a little spring) to wherever you tap, so a change is seen the moment it happens.
 */
@Composable
fun GlassSegmented(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val n = options.size
    val selIndex = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)
    val pos by animateFloatAsState(
        targetValue = selIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "segment",
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier
                .height((40 * (androidx.compose.ui.platform.LocalDensity.current.fontScale / 1.15f).coerceIn(1f, 1.6f)).dp)
                .clip(RoundedCornerShape(20.dp))
                .background(sky.ink.copy(alpha = 0.10f)),
        ) {
            val cell = constraints.maxWidth / n.toFloat()
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(with(androidx.compose.ui.platform.LocalDensity.current) { cell.toDp() })
                    .graphicsLayer { translationX = pos * cell }
                    .padding(3.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color.White),
            )
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { i, (key, label) ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (key != selectedKey) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(key)
                                }
                            }
                            .semantics { role = Role.RadioButton; this.selected = key == selectedKey },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            // The label darkens as the white pill slides under it.
                            color = androidx.compose.ui.graphics.lerp(sky.inkSoft, sky.onWhite, (1f - abs(pos - i)).coerceIn(0f, 1f)),
                            fontSize = 14.sp,
                            fontWeight = if (i == selIndex) FontWeight.SemiBold else FontWeight.Medium,
                            bypassNumerals = true,
                        )
                    }
                }
            }
        }
    }
}

/** A square-ish tile: icon over a short label. For actions that need no explanation. */
@Composable
fun GlassTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enterIndex: Int? = null,
    /** A quiet second line under the label (a reminder's time, say). */
    value: String? = null,
) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val (source, scale) = rememberPress()
    val pressed by source.collectIsPressedAsState()
    val glow by animateFloatAsState(
        targetValue = if (pressed) 1.9f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "tileGlow",
    )
    GlassPanel(
        modifier = modifier
            .then(if (enterIndex != null) Modifier.glassEntrance(enterIndex) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = source, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        cornerRadius = 22.dp,
        tint = glow,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Icon(icon, contentDescription = null, tint = sky.ink, modifier = Modifier.size(24.dp))
            Text(
                label,
                color = sky.ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                // Words never break mid-word; a label too long for its tile ends in "…" instead.
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 15.sp,
            )
            if (value != null) Text(
                value,
                color = sky.inkSoft,
                fontSize = 13.sp,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(top = 0.dp),
            )
        }
    }
}

