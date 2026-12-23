package com.kosic.app.frontend.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.frontend.theme.KosicMotion

/**
 * Shared bounds transform for Poweramp-style artwork morphing, delegated to the
 * unified global [KosicMotion] system so artwork morph and page slide always finish together.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val ArtworkMorphBoundsTransform: BoundsTransform = KosicMotion.artworkMorphBoundsTransform

/**
 * Displays a crisp single cover when a collection has one album, or a 2x2 collage
 * when a playlist/folder spans multiple albums.
 */
@Composable
fun CollectionCoverArt(
    albumIds: List<Long>,
    size: Dp,
    cornerRadius: Dp = 18.dp,
    fallbackIconRes: Int = R.drawable.ic_music_note,
    modifier: Modifier = Modifier,
) {
    val distinct = remember(albumIds) {
        albumIds.filter { it > 0L }.distinct().take(4)
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        when {
            distinct.isEmpty() -> {
                Icon(
                    painter = painterResource(fallbackIconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size((size * 0.42f).coerceIn(20.dp, 64.dp)),
                )
            }

            distinct.size == 1 -> {
                AlbumArt(
                    albumId = distinct.first(),
                    size = size,
                    iconSize = (size * 0.42f).coerceIn(20.dp, 64.dp),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            else -> {
                val cells = when (distinct.size) {
                    2 -> listOf(distinct[0], distinct[1], distinct[1], distinct[0])
                    3 -> listOf(distinct[0], distinct[1], distinct[2], distinct[0])
                    else -> distinct
                }
                val cellSize = size / 2f
                val seam = MaterialTheme.colorScheme.surfaceContainerLow
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(seam),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    ) {
                        AlbumArt(albumId = cells[0], size = cellSize, iconSize = 18.dp, modifier = Modifier.weight(1f).fillMaxHeight())
                        AlbumArt(albumId = cells[1], size = cellSize, iconSize = 18.dp, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    ) {
                        AlbumArt(albumId = cells[2], size = cellSize, iconSize = 18.dp, modifier = Modifier.weight(1f).fillMaxHeight())
                        AlbumArt(albumId = cells[3], size = cellSize, iconSize = 18.dp, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

/**
 * Poweramp-inspired stacked folder artwork cover: a subtle back-tab peeks above
 * the front 2x2 collage card, while [sharedArtworkModifier] attaches cleanly to the
 * morphing front cover.
 */
@Composable
fun FolderStackedCoverArt(
    albumIds: List<Long>,
    size: Dp,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier,
    sharedArtworkModifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Subtle folder back-layer peeking behind top edge
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.76f)
                .height(14.dp)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 5.dp)
                .fillMaxWidth(0.88f)
                .height(14.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        CollectionCoverArt(
            albumIds = albumIds,
            size = size,
            cornerRadius = cornerRadius,
            fallbackIconRes = R.drawable.ic_folder,
            modifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(size)
                .then(sharedArtworkModifier),
        )
    }
}
