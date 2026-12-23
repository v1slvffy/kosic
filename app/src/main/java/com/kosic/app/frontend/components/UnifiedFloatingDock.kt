package com.kosic.app.frontend.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class DockNavItem(
    val label: String,
    val iconRes: Int,
)

data class DockPlayerItem(
    val label: String,
    val iconRes: Int,
    val active: Boolean,
)

/**
 * Single unified floating dock whose two layers stay pre-measured in place and
 * glide 1:1 on the GPU graphicsLayer with [expandProgressProvider].
 */
@Composable
fun UnifiedFloatingDock(
    expandProgressProvider: () -> Float,
    isPlayerInteractive: Boolean,
    navItems: List<DockNavItem>,
    selectedNavIndex: Int,
    onSelectNav: (Int) -> Unit,
    playerItems: List<DockPlayerItem>,
    onSelectPlayerAction: (Int) -> Unit,
    browseScheme: ColorScheme,
    playerScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val dockHeight = 64.dp
    val density = LocalDensity.current
    val dockHeightPx = with(density) { dockHeight.toPx() }

    val progress = expandProgressProvider().coerceIn(0f, 1f)
    val containerColor = lerp(browseScheme.surfaceContainerHigh, playerScheme.surfaceContainerHigh, progress)
    val indicatorColor = lerp(browseScheme.primaryContainer, playerScheme.primaryContainer, progress)
    val selectedColor = lerp(browseScheme.onPrimaryContainer, playerScheme.onPrimaryContainer, progress)
    val unselectedColor = lerp(browseScheme.onSurfaceVariant, playerScheme.onSurfaceVariant, progress)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(dockHeight),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expandProgressProvider().coerceIn(0f, 1f)
                        translationY = -p * dockHeightPx
                        val s = 1f - (p * 0.08f)
                        scaleX = s
                        scaleY = s
                    },
            ) {
                FluidSegmentedBar(
                    items = navItems,
                    selectedIndex = selectedNavIndex,
                    onSelect = onSelectNav,
                    enabled = !isPlayerInteractive,
                    containerColor = Color.Transparent,
                    indicatorColor = indicatorColor,
                    selectedContentColor = selectedColor,
                    unselectedContentColor = unselectedColor,
                    height = dockHeight,
                    cornerRadius = 28.dp,
                    innerPadding = 5.dp,
                ) { item, _, tint ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            painter = painterResource(item.iconRes),
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val activePlayerIndex = playerItems.indexOfFirst { it.active }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expandProgressProvider().coerceIn(0f, 1f)
                        translationY = (1f - p) * dockHeightPx
                        val s = 0.92f + (p * 0.08f)
                        scaleX = s
                        scaleY = s
                    },
            ) {
                FluidSegmentedBar(
                    items = playerItems,
                    selectedIndex = activePlayerIndex,
                    onSelect = onSelectPlayerAction,
                    enabled = isPlayerInteractive,
                    containerColor = Color.Transparent,
                    indicatorColor = indicatorColor,
                    selectedContentColor = selectedColor,
                    unselectedContentColor = unselectedColor,
                    height = dockHeight,
                    cornerRadius = 28.dp,
                    innerPadding = 5.dp,
                ) { item, isHighlighted, tint ->
                    val effectiveTint = if (isHighlighted || item.active) selectedColor else tint
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            painter = painterResource(item.iconRes),
                            contentDescription = item.label,
                            tint = effectiveTint,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = effectiveTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
