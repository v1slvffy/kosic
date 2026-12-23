package com.kosic.app.frontend.screens.library

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.data.AlbumArtLoader
import com.kosic.app.backend.model.AlbumSummary
import com.kosic.app.backend.model.FolderSummary
import com.kosic.app.backend.model.Track
import com.kosic.app.frontend.components.AlbumArt
import com.kosic.app.frontend.components.ArtworkMorphBoundsTransform
import com.kosic.app.frontend.components.CollectionCoverArt
import com.kosic.app.frontend.components.ExpressiveTrackRow
import com.kosic.app.frontend.components.FolderStackedCoverArt
import com.kosic.app.frontend.components.formatDuration

data class CollectionDetail(
    val title: String,
    val subtitle: String,
    val albumId: Long,
    val tracks: List<Track>,
    val sharedKey: String = "",
    val collageAlbumIds: List<Long> = emptyList(),
    val fallbackIconRes: Int = R.drawable.ic_music_note,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun LibraryAlbumGridItem(
    album: AlbumSummary,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
) {
    val sharedKey = "album_${album.albumId}"
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                with(sharedTransitionScope) {
                    AlbumArt(
                        albumId = album.albumId,
                        size = 170.dp,
                        iconSize = 48.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = sharedKey),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = ArtworkMorphBoundsTransform,
                                zIndexInOverlay = 1f,
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    )
                }

                if (album.year > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = album.year.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }

                FilledIconButton(
                    onClick = onQuickPlay,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = stringResource(R.string.action_play_album),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Text(
                text = stringResource(R.string.artist_tracks_subtitle, album.artist, album.tracks.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

/**
 * Poweramp-style Folder grid card with stacked cover art and shared-element artwork morph.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun FolderGridCard(
    folder: FolderSummary,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
) {
    val sharedKey = "folder_${folder.name}"
    val coverIds = remember(folder.tracks) {
        folder.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                with(sharedTransitionScope) {
                    FolderStackedCoverArt(
                        albumIds = coverIds,
                        size = 148.dp,
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth(),
                        sharedArtworkModifier = Modifier.sharedElement(
                            sharedContentState = rememberSharedContentState(key = sharedKey),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = ArtworkMorphBoundsTransform,
                            zIndexInOverlay = 1f,
                        ),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 18.dp, start = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.folder_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                FilledIconButton(
                    onClick = onQuickPlay,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = stringResource(R.string.action_play),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Text(
                text = stringResource(R.string.audio_files_count, folder.tracks.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ArtistRowItem(
    title: String,
    subtitle: String,
    albumIds: List<Long>,
    sharedKey: String,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            with(sharedTransitionScope) {
                CollectionCoverArt(
                    albumIds = albumIds,
                    size = 54.dp,
                    cornerRadius = 16.dp,
                    fallbackIconRes = R.drawable.ic_person,
                    modifier = Modifier
                        .size(54.dp)
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = sharedKey),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = ArtworkMorphBoundsTransform,
                            zIndexInOverlay = 1f,
                        ),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Rich, adaptive Hero Banner detail view for Albums, Artists, Folders, and Smart Playlists.
 * Supports optional Poweramp-style shared-element artwork morphing when hosted in [SharedTransitionScope].
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CollectionDetailView(
    detail: CollectionDetail,
    currentTrackId: Long,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val coverIds = remember(detail.albumId, detail.collageAlbumIds, detail.tracks) {
        when {
            detail.collageAlbumIds.isNotEmpty() -> detail.collageAlbumIds
            detail.albumId > 0L -> listOf(detail.albumId)
            else -> detail.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
        }
    }
    val primarySeedAlbumId = coverIds.firstOrNull() ?: detail.albumId
    var seedColor by remember(primarySeedAlbumId) {
        mutableStateOf(AlbumArtLoader.peekSeedColorArgb(primarySeedAlbumId)?.let { Color(it) })
    }
    LaunchedEffect(primarySeedAlbumId) {
        if (seedColor == null && primarySeedAlbumId > 0L) {
            seedColor = AlbumArtLoader.loadSeedColorArgb(context, primarySeedAlbumId)?.let { Color(it) }
        }
    }

    val heroSurfaceColor = if (seedColor != null) {
        lerp(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            seedColor!!,
            if (isDark) 0.20f else 0.12f,
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val totalDurationMs = remember(detail.tracks) {
        detail.tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    }

    val artSharedModifier = if (
        sharedTransitionScope != null &&
        animatedVisibilityScope != null &&
        detail.sharedKey.isNotBlank()
    ) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = detail.sharedKey),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = ArtworkMorphBoundsTransform,
                zIndexInOverlay = 1f,
            )
        }
    } else {
        Modifier
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalIconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Expressive Adaptive Hero Header Card
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = heroSurfaceColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CollectionCoverArt(
                        albumIds = coverIds,
                        size = 176.dp,
                        cornerRadius = 26.dp,
                        fallbackIconRes = detail.fallbackIconRes,
                        modifier = Modifier
                            .size(176.dp)
                            .then(artSharedModifier),
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (totalDurationMs > 0L) {
                                "${detail.subtitle} · ${formatDuration(totalDurationMs)}"
                            } else {
                                detail.subtitle
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onPlayAll,
                            enabled = detail.tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play))
                        }
                        FilledTonalButton(
                            onClick = onShuffle,
                            enabled = detail.tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_shuffle))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (detail.tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.collection_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(detail.tracks, key = { it.id }) { track ->
                ExpressiveTrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isFavorite = track.id in favoriteIds,
                    onClick = { onPlayTrack(track) },
                    onMoreClick = { onTrackMore(track) },
                )
            }
        }
    }
}
