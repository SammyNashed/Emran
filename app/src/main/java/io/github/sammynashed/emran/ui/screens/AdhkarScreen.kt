package io.github.sammynashed.emran.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Brightness5
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sammynashed.emran.data.assets.AdhkarFolder
import io.github.sammynashed.emran.ui.design.GlassIconButton
import io.github.sammynashed.emran.ui.design.GlassPanel
import io.github.sammynashed.emran.ui.design.GlassSectionLabel
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.GlassDivider
import io.github.sammynashed.emran.ui.design.pressRow
import io.github.sammynashed.emran.ui.design.ScreenHeader
import io.github.sammynashed.emran.ui.design.Space
import io.github.sammynashed.emran.ui.localization.LocalAppLanguage
import io.github.sammynashed.emran.ui.localization.Text
import io.github.sammynashed.emran.ui.viewmodel.AdhkarViewModel

/** Adhkar on the sky: the daily ones first, then Hisn al-Muslim by theme. */
@Composable
fun AdhkarScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToCategory: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    onBookmarks: () -> Unit = {},
    viewModel: AdhkarViewModel = viewModel(),
) {
    val lang = LocalAppLanguage.current
    val ar = lang == "ar"
    val sky = LocalSky.current
    val folders by viewModel.folders.collectAsState()
    val categories by viewModel.categories.collectAsState()

    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        ScreenHeader(
            title = if (ar) "الأذكار" else "Adhkar",
            onBack = onNavigateBack,
            actions = {
                GlassIconButton(Icons.Outlined.Search, if (ar) "بحث" else "Search", onSearch)
                GlassIconButton(Icons.Outlined.BookmarkBorder, if (ar) "المحفوظات" else "Saved", onBookmarks)
            },
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(330.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 124.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.xl),
        ) {
            val core = folders.filter { !it.isHisn }
            val hisn = folders.filter { it.isHisn }
            itemsIndexed(core, key = { _, f -> f.id }) { _, folder ->
                val emptyMine = folder.id == io.github.sammynashed.emran.data.assets.MyAdhkar.FOLDER_ID && folder.items.isEmpty()
                AdhkarFolderWidget(
                    folder = folder,
                    lang = lang,
                    countLabel = if (emptyMine) (if (ar) "أضف ذكرك" else "Add your own") else null,
                ) { onNavigateToDetail(folder.id) }
            }
            if (hisn.isNotEmpty() && categories.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = Space.lg)) {
                        GlassSectionLabel(if (ar) "حصن المسلم" else "Hisn al-Muslim")
                        Text(
                            text = if (ar) "${hisn.size} بابًا في ${categories.size} أقسام."
                            else "${hisn.size} chapters in ${categories.size} themes.",
                            color = sky.inkSoft, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                // Prefixed: a category shares its id with a core folder ("prayer"), and a lazy grid
                // crashes on a repeated key as soon as it scrolls to the second one.
                items(categories, key = { "category-${it.id}" }) { cat ->
                    val n = hisn.count { it.category == cat.id }
                    AdhkarFolderWidget(
                        folder = AdhkarFolder(
                            id = "category-${cat.id}", titleEn = cat.titleEn, titleAr = cat.titleAr,
                            icon = cat.icon, color = cat.color, items = emptyList(),
                        ),
                        lang = lang,
                        countLabel = chapterCountLabel(n, lang),
                    ) { onNavigateToCategory(cat.id) }
                }
            }
        }
    }
}

/**
 * "19 adhkar" / "١٩ ذكر", with Arabic pluralisation that matches the count
 * rather than always using the plural form.
 */
fun adhkarCountLabel(count: Int, lang: String): String = when {
    lang != "ar" -> if (count == 1) "1 dhikr" else "$count adhkar"
    count == 1 -> "ذكر واحد"
    count == 2 -> "ذكران"
    count in 3..10 -> "$count أذكار"
    else -> "$count ذكراً"
}

fun chapterCountLabel(count: Int, lang: String): String = when {
    lang != "ar" -> if (count == 1) "1 chapter" else "$count chapters"
    count == 1 -> "باب واحد"
    count == 2 -> "بابان"
    count in 3..10 -> "$count أبواب"
    else -> "$count باباً"
}

/** Icon names used in adhkar.json. To add one, add it here and to SUPPORTED_ICONS in tools/import_adhkar.py. */
@Composable
fun adhkarIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector = when (name) {
    "WbSunny" -> Icons.Default.WbSunny
    "NightsStay" -> Icons.Default.NightsStay
    "Mosque" -> Icons.Default.Mosque
    "Bedtime" -> Icons.Default.Bedtime
    "Brightness5" -> Icons.Default.Brightness5
    "Home" -> Icons.Default.Home
    // Material has no praying figure (its "SelfImprovement" is a yoga pose), so this is drawn: res/drawable/ic_prayer.xml.
    "Praying" -> androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = io.github.sammynashed.emran.R.drawable.ic_prayer)
    "Shield" -> Icons.Default.Shield
    "Favorite" -> Icons.Default.Favorite
    "Cloud" -> Icons.Default.Cloud
    "Restaurant" -> Icons.Default.Restaurant
    "Groups" -> Icons.Default.Groups
    "Flight" -> Icons.Default.Flight
    else -> Icons.Default.Book
}

/** A folder of adhkar as one line on the ground: its icon, its name, how many it holds. */
@Composable
fun AdhkarFolderWidget(
    folder: AdhkarFolder,
    lang: String,
    modifier: Modifier = Modifier,
    /** Overrides "N adhkar", e.g. for a category that holds chapters. */
    countLabel: String? = null,
    titleLines: Int = 2,
    onClick: () -> Unit,
) {
    val sky = LocalSky.current
    Column(modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().pressRow(onClick).heightIn(min = 62.dp).padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(adhkarIcon(folder.icon), contentDescription = null, tint = sky.ink.copy(alpha = 0.85f), modifier = Modifier.size(23.dp))
            Text(
                text = if (lang == "ar") folder.titleAr else folder.titleEn, color = sky.ink, fontSize = 18.sp, lineHeight = 25.sp,
                maxLines = titleLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 18.dp, end = 12.dp),
            )
            Text(countLabel ?: adhkarCountLabel(folder.items.size, lang), color = sky.inkSoft, fontSize = 14.sp, maxLines = 1)
        }
        GlassDivider()
    }
}

/** The chapters of one Hisn al-Muslim theme, as the same square cards as the top-level page. */
@Composable
fun AdhkarCategoryScreen(
    categoryId: String,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    viewModel: AdhkarViewModel = viewModel(),
) {
    val lang = LocalAppLanguage.current
    val folders by viewModel.folders.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val category = categories.firstOrNull { it.id == categoryId }
    val chapters = folders.filter { it.category == categoryId }

    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        ScreenHeader(
            title = if (lang == "ar") category?.titleAr.orEmpty() else category?.titleEn.orEmpty(),
            subtitle = chapterCountLabel(chapters.size, lang),
            onBack = onNavigateBack,
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(330.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 124.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.xl),
        ) {
            items(chapters, key = { it.id }) { folder ->
                // Chapter titles are sentences ("What to say upon completing ablution"),
                // so they get three lines and take the category's icon.
                AdhkarFolderWidget(
                    folder = folder.copy(icon = category?.icon ?: folder.icon, color = category?.color ?: folder.color),
                    lang = lang,
                    titleLines = 3,
                ) { onNavigateToDetail(folder.id) }
            }
        }
    }
}
