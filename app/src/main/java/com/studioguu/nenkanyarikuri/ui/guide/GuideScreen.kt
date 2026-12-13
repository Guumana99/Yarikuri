package com.studioguu.nenkanyarikuri.ui.guide

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.common.Chevron
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.QuietButton
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import java.io.IOException

const val GUIDE_PAGER_TAG = "guide_pager"

private const val LIST = -1

/**
 * How to use the app: the list of themes, and a theme's pages to be turned sideways. It has its own
 * heading, so that going back from a theme leads to the list and from the list out ([onClose]).
 */
@Composable
fun GuideScreen(onClose: () -> Unit) {
    var theme by rememberSaveable { mutableIntStateOf(LIST) }
    val toList = { theme = LIST }
    val back = if (theme == LIST) onClose else toList
    BackHandler(onBack = back)
    val shown = GUIDE_THEMES.getOrNull(theme)

    // Nothing lies under the guide to keep it off the system's navigation bar.
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) {
                Icon(ImageVector.vectorResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
            Text(
                stringResource(shown?.title ?: R.string.guide_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        if (shown == null) {
            ThemeList { theme = it }
        } else {
            key(theme) { Pages(shown, onList = toList) }
        }
    }
}

@Composable
private fun ThemeList(onOpen: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GUIDE_THEMES.forEachIndexed { index, theme ->
            SettingRow(
                title = stringResource(R.string.guide_numbered, index + 1, stringResource(theme.title)),
                summary = stringResource(theme.summary),
                onClick = { onOpen(index) },
                trailing = { Chevron() },
            )
        }
    }
}

@Composable
private fun Pages(theme: GuideTheme, onList: () -> Unit) {
    val pager = rememberPagerState { theme.pages.size }
    Column(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.weight(1f).testTag(GUIDE_PAGER_TAG)) { index ->
            Page(theme.pages[index], onList.takeIf { index == theme.pages.lastIndex })
        }
        Dots(pager.currentPage, theme.pages.size)
    }
}

/** The image and its words: one above the other upright, side by side when turned sideways. */
@Composable
private fun Page(page: GuidePage, onList: (() -> Unit)?) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val words: @Composable () -> Unit = {
            Text(stringResource(page.text), style = MaterialTheme.typography.bodyLarge)
            if (onList != null) {
                QuietButton(stringResource(R.string.guide_to_list), onClick = onList, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
            }
        }
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize().padding(horizontal = PAGE_PADDING)) {
                Picture(page, Modifier.weight(1f).fillMaxHeight())
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp),
                ) { words() }
            }
        } else {
            val pictureHeight = maxHeight * 0.65f
            // Scrolls, so that large type is never cut off.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PAGE_PADDING)) {
                Picture(page, Modifier.fillMaxWidth().height(pictureHeight))
                Column(Modifier.padding(vertical = 12.dp)) { words() }
            }
        }
    }
}

@Composable
private fun Picture(page: GuidePage, modifier: Modifier) {
    val context = LocalContext.current
    val image = remember(page.image) { loadGuideImage(context, page.image) }
    val label = stringResource(R.string.guide_image_placeholder, stringResource(page.screen))
    if (image != null) {
        Image(image, contentDescription = label, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier.background(AppTheme.colors.surface), contentAlignment = Alignment.Center) {
            Text(
                label,
                color = AppTheme.colors.textSub,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

/** The image of [name] under assets/guide, or null while there is none. */
private fun loadGuideImage(context: Context, name: String): ImageBitmap? = try {
    context.assets.open("guide/$name").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
} catch (e: IOException) {
    null
}

@Composable
private fun Dots(current: Int, count: Int) {
    val description = stringResource(R.string.guide_page_of, current + 1, count)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { index ->
            val color = if (index == current) AppTheme.colors.accent else AppTheme.colors.line
            Box(Modifier.padding(horizontal = 4.dp).size(8.dp).background(color, CircleShape))
        }
    }
}
