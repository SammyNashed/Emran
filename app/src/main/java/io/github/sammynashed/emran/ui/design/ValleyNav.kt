package io.github.sammynashed.emran.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.ui.localization.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Emran's own thin-line tab icons, drawn for the valley: a sun over the hills, a book, prayer beads, a compass, two dials. */
object ValleyIcons {
    private fun icon(name: String, vararg lines: String, dots: String? = null): ImageVector =
        ImageVector.Builder(name, 26.dp, 26.dp, 24f, 24f).apply {
            for (l in lines) addPath(
                PathParser().parsePathString(l).toNodes(), stroke = SolidColor(Color.White), strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            if (dots != null) addPath(PathParser().parsePathString(dots).toNodes(), fill = SolidColor(Color.White))
        }.build()

    private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    val Today = icon("today", "M3 13.5C6 8 9 6 12 6s6 2 9 7.5M2.5 18h19M12 2.2v0.6", circle(12f, 13f, 2.6f))
    val Quran = icon("quran", "M12 6.5C9.5 4.7 6.5 4.3 3 4.5v13c3.5 -0.2 6.5 0.2 9 2c2.5 -1.8 5.5 -2.2 9 -2v-13c-3.5 -0.2 -6.5 0.2 -9 2zM12 6.5v13")
    val Dhikr = icon(
        "dhikr", "M12 17.5v4M10.3 21.5h3.4",
        dots = (0 until 12).joinToString("") { val a = it * PI / 6; circle(12f + 7f * sin(a).toFloat(), 10f - 7f * cos(a).toFloat(), 1.55f) },
    )
    val Qibla = icon("qibla", circle(12f, 12f, 9f), "M15.8 8.2l-2.3 5.3l-5.3 2.3l2.3 -5.3z")
    val More = icon("more", "M4 8h10M18 8h2M4 16h2M10 16h10", circle(16f, 8f, 2f), circle(8f, 16f, 2f))
}

class NavTab(val key: String, val label: String, val icon: ImageVector)

fun valleyTabs(ar: Boolean): List<NavTab> = listOf(
    NavTab("home", if (ar) "اليوم" else "Today", ValleyIcons.Today),
    NavTab("quran", if (ar) "القرآن" else "Quran", ValleyIcons.Quran),
    NavTab("dhikr", if (ar) "الذكر" else "Dhikr", ValleyIcons.Dhikr),
    NavTab("qibla", if (ar) "القبلة" else "Qibla", ValleyIcons.Qibla),
    NavTab("finetune", if (ar) "المزيد" else "More", ValleyIcons.More),
)

/**
 * The five tabs, standing straight on the ground: no bar, no pill, no border. Lists that scroll under them sink into
 * the ground's own colour first, so nothing ever shows through the labels.
 */
@Composable
fun ValleyNavBar(tabs: List<NavTab>, selectedKey: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val ground = LocalSky.current.ground
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val fade = 20.dp.toPx()
                drawRect(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground), startY = 0f, endY = fade), size = Size(size.width, fade))
                // Down past the gesture bar as well.
                drawRect(ground, Offset(0f, fade - 1f), Size(size.width, size.height + 80.dp.toPx()))
            }
            .padding(top = 18.dp, bottom = 4.dp, start = 10.dp, end = 10.dp)
            .selectableGroup()
            .testTag("app_bottom_nav"),
    ) {
        tabs.forEach { NavItem(it, it.key == selectedKey, onSelect, Modifier.weight(1f).testTag("nav_${it.key}")) }
    }
}

/** The same tabs standing on the side in landscape. */
@Composable
fun ValleyNavRail(tabs: List<NavTab>, selectedKey: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.width(92.dp).fillMaxHeight().padding(vertical = 8.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        tabs.forEach { NavItem(it, it.key == selectedKey, onSelect, Modifier.fillMaxWidth().weight(1f, fill = false).testTag("nav_${it.key}_landscape")) }
    }
}

@Composable
private fun NavItem(tab: NavTab, on: Boolean, onSelect: (String) -> Unit, modifier: Modifier) {
    val sky = LocalSky.current
    val haptic = LocalHapticFeedback.current
    val tint by animateColorAsState(sky.ink.copy(alpha = if (on) 1f else 0.66f), tween(200), label = "tab")
    val fs = LocalDensity.current.fontScale
    Column(
        modifier
            .heightIn(min = 56.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!on) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(tab.key)
            }
            .semantics(mergeDescendants = true) { role = Role.Tab; selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(5.dp))
        Text(
            tab.label, color = tint, fontSize = (13f * minOf(fs, 1.25f) / fs).sp, lineHeight = (17f * minOf(fs, 1.25f) / fs).sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false,
        )
    }
}
