package dev.roundwear.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState as FoundationPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.wear.compose.foundation.pager.PagerState
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.VerticalPageIndicator
import kotlin.math.abs

/**
 * Accepts ViewPager2's onPageScrolled(position, positionOffset, ...) convention.
 * A single integer page position plus signed offset is passed to the Wear renderer.
 */
@Composable
fun XwViscousPageIndicator(position: Int, positionOffset: Float, pageCount: Int,
                           modifier: Modifier = Modifier, vertical: Boolean = false,
                           selected: Color = Color.White, unselected: Color = Color.White.copy(alpha = .3f),
                           background: Color = Color.Transparent) {
    if (pageCount < 2) return
    val page = (position + positionOffset).coerceIn(0f, pageCount - 1f)
    val nearest = (page + .5f).toInt()
    val state = remember(nearest, page, pageCount) { PagerState(nearest, page - nearest) { pageCount } }
    if (vertical) VerticalPageIndicator(state, modifier, selected, unselected, background)
    else HorizontalPageIndicator(state, modifier, selected, unselected, background)
}

/** Mirrors the fade curve in HorizontalPageTransformerOS4. */
@Composable
fun XwHorizontalPager(state: FoundationPagerState, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    HorizontalPager(state, modifier) { index ->
        Box(Modifier.fillMaxSize().graphicsLayer {
            val distance = abs(index - state.currentPage - state.currentPageOffsetFraction)
            alpha = (1f - 2f * distance).coerceIn(0f, 1f)
        }) { content(index) }
    }
}
