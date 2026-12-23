package com.kosic.app.frontend.theme

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset

/**
 * Single global motion source of truth for all page-level navigation transitions
 * (Settings overlays, Settings sub-pages, Equalizer, Albums, Folders, Artists, Playlists).
 *
 * Uses crisp, opaque full-width horizontal slides (zero fade, zero bounce) with an
 * identically timed artwork morph curve so no exiting screen ever lingers or ghosts.
 */
object KosicMotion {
    const val PAGE_ENTER_MS = 175
    const val PAGE_EXIT_MS = 165

    private val pageEnterSpec = tween<IntOffset>(
        durationMillis = PAGE_ENTER_MS,
        easing = FastOutSlowInEasing,
    )
    private val pageExitSpec = tween<IntOffset>(
        durationMillis = PAGE_EXIT_MS,
        easing = FastOutSlowInEasing,
    )

    fun pageTransition(forward: Boolean): ContentTransform = if (forward) {
        ContentTransform(
            targetContentEnter = slideInHorizontally(animationSpec = pageEnterSpec) { it },
            initialContentExit = slideOutHorizontally(animationSpec = pageExitSpec) { -it / 5 },
            targetContentZIndex = 1f,
            sizeTransform = null,
        )
    } else {
        ContentTransform(
            targetContentEnter = slideInHorizontally(animationSpec = pageEnterSpec) { -it / 5 },
            initialContentExit = slideOutHorizontally(animationSpec = pageExitSpec) { it },
            targetContentZIndex = 0f,
            sizeTransform = null,
        )
    }

    fun overlayEnter(): EnterTransition =
        slideInHorizontally(animationSpec = pageEnterSpec) { it }

    fun overlayExit(): ExitTransition =
        slideOutHorizontally(animationSpec = pageExitSpec) { it }

    @OptIn(ExperimentalSharedTransitionApi::class)
    val artworkMorphBoundsTransform = BoundsTransform { _: Rect, _: Rect ->
        tween(
            durationMillis = PAGE_EXIT_MS,
            easing = FastOutSlowInEasing,
        )
    }
}
