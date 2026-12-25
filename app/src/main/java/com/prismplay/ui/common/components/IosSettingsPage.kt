package com.prismplay.ui.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur

/**
 * iOS scroll edge: whatever scrolls up under the status bar is blurred, hardest at the top
 * and easing to nothing a little below it. Built from three blurred copies of [backdrop],
 * each stronger one fading out sooner, so the blur grows smoothly towards the top edge.
 * Below Android 12, where live blur is missing, it fades to the page colour instead.
 */
@Composable
fun ProgressiveTopBlur(backdrop: Backdrop, modifier: Modifier = Modifier, extra: Dp = 40.dp) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val page = MaterialTheme.colorScheme.background
    val height = statusBar + extra
    if (!isFrostedGlassSupported) {
        Box(
            modifier
                .fillMaxWidth()
                .height(height)
                .background(Brush.verticalGradient(listOf(page, page.copy(alpha = 0.85f), Color.Transparent)))
        )
        return
    }
    // (blur radius, where its mask reaches zero, page tint at the very top)
    val layers = listOf(
        Triple(4.dp, 1.00f, 0f),
        Triple(12.dp, 0.70f, 0f),
        Triple(26.dp, 0.45f, 0.45f)
    )
    Box(modifier.fillMaxWidth().height(height)) {
        layers.forEach { (radius, reach, tint) ->
            val mask = Brush.verticalGradient(
                0f to Color.Black,
                reach * 0.45f to Color.Black,
                reach to Color.Transparent
            )
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(radius.toPx()) },
                        onDrawSurface = {
                            if (tint > 0f) {
                                drawRect(Brush.verticalGradient(listOf(page.copy(alpha = tint), Color.Transparent)))
                            }
                        }
                    )
            )
        }
    }
}


/**
 * Back button and actions pinned at the top of a page, above the progressive blur.
 * They sample [backdrop], the scrolling page, so the glass bends what passes beneath.
 */
@Composable
fun BoxScope.FloatingPageControls(
    backdrop: Backdrop,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {}
) {
    CompositionLocalProvider(LocalLiquidBackdrop provides backdrop) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) GlassBackButton(onClick = onBack)
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
}

/** Room left at the top of a page for the floating back button row. */
val FloatingControlsHeight = 56.dp

/** Large title (and optional back button), the first thing on a page; it scrolls away. */
@Composable
fun IosPageHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    titleSize: Int = 30,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) GlassBackButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp))
        Text(
            text = title,
            fontSize = titleSize.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = titleModifier.weight(1f).padding(start = 4.dp)
        )
        actions()
    }
}

/**
 * Settings sub page: header and options scroll together under a progressive top blur.
 * [overlay] is drawn above the list, for things that must stay put such as a preview.
 */
@Composable
fun IosSettingsPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    bottomInset: Dp = 0.dp,
    topInset: Dp = 0.dp,
    actions: @Composable RowScope.() -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val backdrop = rememberLayerBackdrop()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = navBar + bottomInset + 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            Spacer(Modifier.statusBarsPadding().height(FloatingControlsHeight - 16.dp + topInset))
            IosPageHeader(title = title, onBack = null, titleSize = 30)
            content()
        }
        ProgressiveTopBlur(backdrop, extra = FloatingControlsHeight + topInset + 8.dp)
        overlay()
        FloatingPageControls(backdrop, onBack, actions)
    }
}

/** Lazy flavour of [IosSettingsPage] for long lists. */
@Composable
fun IosSettingsLazyPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    spacing: Dp = 16.dp,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val backdrop = rememberLayerBackdrop()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = statusBar + FloatingControlsHeight - 16.dp, bottom = navBar + 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            item(key = "ios_page_header") {
                IosPageHeader(title = title, onBack = null, titleSize = 30)
            }
            content()
        }
        ProgressiveTopBlur(backdrop, extra = FloatingControlsHeight + 8.dp)
        FloatingPageControls(backdrop, onBack, actions)
    }
}
