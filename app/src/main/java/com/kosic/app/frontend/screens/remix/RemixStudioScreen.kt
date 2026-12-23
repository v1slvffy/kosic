package com.kosic.app.frontend.screens.remix

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.PlaybackSpeedPresets
import com.kosic.app.backend.model.RemixClip
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.ScheduledRemixClip
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.TransitionStyle
import com.kosic.app.backend.player.RemixPlaybackState
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.components.AlbumArt
import com.kosic.app.frontend.components.FluidSegmentedBar
import com.kosic.app.frontend.components.formatDuration
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class InspectorTab(val label: String) {
    TRIM("Trim & Cue"),
    TRANSITION("Transition"),
    AUDIO("Audio"),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RemixStudioScreen(
    uiState: KosicUiState,
    playbackState: RemixPlaybackState,
    openProjectId: String?,
    onOpenProject: (String?) -> Unit,
    onBack: () -> Unit,
    onCreateProject: (String) -> String,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAddClip: (String, Track) -> Unit,
    onUpdateClip: (String, String, (RemixClip) -> RemixClip) -> Unit,
    onSplitClip: (String, String) -> Unit,
    onDuplicateClip: (String, String) -> Unit,
    onMoveClip: (String, Int, Int) -> Unit,
    onRemoveClip: (String, String) -> Unit,
    onPlayProject: (String, Long) -> Unit,
    onTogglePlayPause: (String) -> Unit,
    onSeek: (String, Long) -> Unit,
    onPreviewTransition: (String, Int) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProject = remember(uiState.remixProjects, openProjectId) {
        uiState.remixProjects.firstOrNull { it.id == openProjectId }
    }

    if (activeProject != null) {
        RemixProjectEditor(
            project = activeProject,
            allTracks = uiState.tracks,
            trackMap = uiState.trackMap,
            playbackState = playbackState,
            onBackToList = { onOpenProject(null) },
            onRenameProject = { newName -> onRenameProject(activeProject.id, newName) },
            onAddClip = { track -> onAddClip(activeProject.id, track) },
            onUpdateClip = { clipId, transform -> onUpdateClip(activeProject.id, clipId, transform) },
            onSplitClip = { clipId -> onSplitClip(activeProject.id, clipId) },
            onDuplicateClip = { clipId -> onDuplicateClip(activeProject.id, clipId) },
            onMoveClip = { from, to -> onMoveClip(activeProject.id, from, to) },
            onRemoveClip = { clipId -> onRemoveClip(activeProject.id, clipId) },
            onTogglePlayPause = { onTogglePlayPause(activeProject.id) },
            onSeek = { ms -> onSeek(activeProject.id, ms) },
            onPreviewTransition = { idx -> onPreviewTransition(activeProject.id, idx) },
            onStop = onStop,
            modifier = modifier,
        )
    } else {
        RemixProjectListView(
            projects = uiState.remixProjects,
            trackMap = uiState.trackMap,
            playbackState = playbackState,
            onBack = onBack,
            onOpenProject = onOpenProject,
            onCreateProject = { name ->
                val createdId = onCreateProject(name)
                onOpenProject(createdId)
            },
            onDeleteProject = onDeleteProject,
            onPlayToggle = { id ->
                if (playbackState.projectId == id && playbackState.isPlaying) {
                    onTogglePlayPause(id)
                } else {
                    onPlayProject(id, 0L)
                }
            },
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemixProjectListView(
    projects: List<RemixProject>,
    trackMap: Map<Long, Track>,
    playbackState: RemixPlaybackState,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    onCreateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onPlayToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RemixProject?>(null) }
    val burstShape = MaterialShapes.SoftBurst.toShape()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalIconButton(onClick = onBack) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                        Column {
                            Text("Remix Studio", style = MaterialTheme.typography.displaySmall)
                            Text(
                                "Live offline timeline mixer",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    FilledTonalButton(onClick = { showCreateDialog = true }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            // Feature Intro Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(burstShape)
                                .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_smooth_mix),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Blend Multiple Songs Live",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Trim Cue In/Out, split clips, set Bass Swap or Filter transitions, and play seamlessly on Dual-Deck — zero heavy file exports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            )
                        }
                    }
                }
            }

            if (projects.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("No remix projects yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Start your first continuous mix by combining songs on the timeline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = { showCreateDialog = true }) {
                                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create First Remix")
                            }
                        }
                    }
                }
            } else {
                items(projects, key = { it.id }) { proj ->
                    val schedule = remember(proj, trackMap) { proj.buildSchedule(trackMap) }
                    val totalMs = schedule.lastOrNull()?.timelineEndMs ?: 0L
                    val coverId = schedule.firstOrNull()?.track?.albumId ?: -1L
                    val isPlayingThis = playbackState.projectId == proj.id && playbackState.isPlaying

                    Surface(
                        onClick = { onOpenProject(proj.id) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (isPlayingThis) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AlbumArt(
                                albumId = coverId,
                                size = 56.dp,
                                iconSize = 24.dp,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${schedule.size} clips · ${formatDuration(totalMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { onPlayToggle(proj.id) },
                                enabled = schedule.isNotEmpty(),
                            ) {
                                Icon(
                                    painter = painterResource(if (isPlayingThis) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = if (isPlayingThis) "Pause remix" else "Play remix",
                                )
                            }
                            IconButton(onClick = { deleteTarget = proj }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Delete remix",
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Remix Project", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Mix title (e.g. Night Drive Mix)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onCreateProject(name.trim())
                        showCreateDialog = false
                    },
                ) {
                    Text("Create & Open")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("Original audio files on your device remain untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(target.id)
                        deleteTarget = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemixProjectEditor(
    project: RemixProject,
    allTracks: List<Track>,
    trackMap: Map<Long, Track>,
    playbackState: RemixPlaybackState,
    onBackToList: () -> Unit,
    onRenameProject: (String) -> Unit,
    onAddClip: (Track) -> Unit,
    onUpdateClip: (String, (RemixClip) -> RemixClip) -> Unit,
    onSplitClip: (String) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onMoveClip: (Int, Int) -> Unit,
    onRemoveClip: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPreviewTransition: (Int) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val schedule = remember(project, trackMap) { project.buildSchedule(trackMap) }
    val totalDurationMs = schedule.lastOrNull()?.timelineEndMs ?: 0L
    val isThisProject = playbackState.projectId == project.id
    val isPlaying = isThisProject && playbackState.isPlaying
    val currentTimelineMs = if (isThisProject) playbackState.timelinePositionMs else 0L

    var selectedClipId by remember(project.id) { mutableStateOf(project.clips.firstOrNull()?.id) }
    val selectedSlot = schedule.firstOrNull { it.clip.id == selectedClipId } ?: schedule.firstOrNull()
    var inspectorTab by remember { mutableStateOf(InspectorTab.TRIM) }
    var showAddSongDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 18.dp else 30.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "remixPlayCorner",
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        ) {
            // Top Studio Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        FilledTonalIconButton(onClick = onBackToList) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRenameDialog = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${formatDuration(currentTimelineMs)} / ${formatDuration(totalDurationMs)} · ${schedule.size} clips",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { showAddSongDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Song", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Live Dual-Deck Monitor Strip
            item {
                DualDeckMonitorCard(
                    playbackState = if (isThisProject) playbackState else RemixPlaybackState(),
                )
            }

            // CapCut-Style 2-Lane Staggered Visual Timeline
            item {
                CapCutTimelineCard(
                    schedule = schedule,
                    totalDurationMs = totalDurationMs,
                    playheadMs = currentTimelineMs,
                    selectedClipId = selectedSlot?.clip?.id,
                    onSelectClip = { selectedClipId = it },
                    onSeekTimeline = onSeek,
                    onAddSong = { showAddSongDialog = true },
                )
            }

            // Studio Transport Controls
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val prevIdx = ((selectedSlot?.index ?: 0) - 1).coerceAtLeast(0)
                                schedule.getOrNull(prevIdx)?.let {
                                    selectedClipId = it.clip.id
                                    onSeek(it.timelineStartMs)
                                }
                            },
                            enabled = schedule.isNotEmpty(),
                        ) {
                            Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = "Previous clip")
                        }

                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            enabled = schedule.isNotEmpty(),
                            shape = RoundedCornerShape(playCorner.coerceAtLeast(0.dp)),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.size(width = 72.dp, height = 56.dp),
                        ) {
                            Icon(
                                painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                contentDescription = if (isPlaying) "Pause" else "Play mix",
                                modifier = Modifier.size(30.dp),
                            )
                        }

                        FilledTonalIconButton(
                            onClick = {
                                val nextIdx = ((selectedSlot?.index ?: 0) + 1).coerceAtMost(schedule.lastIndex)
                                schedule.getOrNull(nextIdx)?.let {
                                    selectedClipId = it.clip.id
                                    onSeek(it.timelineStartMs)
                                }
                            },
                            enabled = schedule.isNotEmpty(),
                        ) {
                            Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next clip")
                        }

                        val canPreview = selectedSlot != null && selectedSlot.index < schedule.lastIndex
                        FilledTonalButton(
                            onClick = {
                                selectedSlot?.let { onPreviewTransition(it.index) }
                            },
                            enabled = canPreview,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(painterResource(R.drawable.ic_smooth_mix), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Preview", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // CapCut-Style Selected Clip Inspector (FluidSegmentedBar Tabs)
            if (selectedSlot != null) {
                item {
                    val tabs = InspectorTab.entries
                    FluidSegmentedBar(
                        items = tabs,
                        selectedIndex = tabs.indexOf(inspectorTab),
                        onSelect = { idx -> inspectorTab = tabs[idx] },
                        height = 44.dp,
                        cornerRadius = 22.dp,
                    ) { tab, _, tint ->
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }

                item {
                    ClipInspectorPanel(
                        slot = selectedSlot,
                        totalClips = schedule.size,
                        nextSlot = schedule.getOrNull(selectedSlot.index + 1),
                        activeTab = inspectorTab,
                        onUpdateClip = { transform -> onUpdateClip(selectedSlot.clip.id, transform) },
                        onSplit = { onSplitClip(selectedSlot.clip.id) },
                        onDuplicate = { onDuplicateClip(selectedSlot.clip.id) },
                        onMoveLeft = {
                            if (selectedSlot.index > 0) onMoveClip(selectedSlot.index, selectedSlot.index - 1)
                        },
                        onMoveRight = {
                            if (selectedSlot.index < schedule.lastIndex) onMoveClip(selectedSlot.index, selectedSlot.index + 1)
                        },
                        onRemove = {
                            onRemoveClip(selectedSlot.clip.id)
                            selectedClipId = schedule.firstOrNull { it.clip.id != selectedSlot.clip.id }?.clip?.id
                        },
                        onPreviewTransition = { onPreviewTransition(selectedSlot.index) },
                    )
                }
            }
        }
    }

    if (showAddSongDialog) {
        AddSongToRemixDialog(
            tracks = allTracks,
            onAddTrack = { track ->
                onAddClip(track)
            },
            onDismiss = { showAddSongDialog = false },
        )
    }

    if (showRenameDialog) {
        var name by remember(project.name) { mutableStateOf(project.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Remix") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onRenameProject(name.trim())
                        showRenameDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DualDeckMonitorCard(playbackState: RemixPlaybackState) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Dual-Deck Live Output", style = MaterialTheme.typography.labelLarge)
                if (playbackState.isInTransition) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "MIXING · ${playbackState.transitionLabel} ${(playbackState.transitionProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                } else {
                    Text(
                        text = if (playbackState.isPlaying) "Playing" else "Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DeckMeterBox(
                    deckLabel = "DECK A",
                    title = playbackState.deckATitle.ifBlank { "Idle" },
                    level = playbackState.deckAVolume,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                DeckMeterBox(
                    deckLabel = "DECK B",
                    title = playbackState.deckBTitle.ifBlank { "Idle" },
                    level = playbackState.deckBVolume,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DeckMeterBox(
    deckLabel: String,
    title: String,
    level: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(deckLabel, style = MaterialTheme.typography.labelSmall, color = accent)
                Text("${(level.coerceIn(0f, 1f) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(level.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
            }
        }
    }
}

/**
 * CapCut-inspired staggered 2-lane audio timeline with time ruler, waveform bars,
 * shaded overlap/crossfade zones, clip selection, and tappable playhead scrubbing.
 */
@Composable
private fun CapCutTimelineCard(
    schedule: List<ScheduledRemixClip>,
    totalDurationMs: Long,
    playheadMs: Long,
    selectedClipId: String?,
    onSelectClip: (String) -> Unit,
    onSeekTimeline: (Long) -> Unit,
    onAddSong: () -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current

    // Scale: 1 second = 3.2 dp (compact yet readable for full songs, min 320 dp width)
    val dpPerSec = 3.2f
    val totalSecs = (totalDurationMs / 1000f).coerceAtLeast(30f)
    val timelineWidthDp = (totalSecs * dpPerSec).dp.coerceAtLeast(320.dp)
    val timelineWidthPx = with(density) { timelineWidthDp.toPx() }.coerceAtLeast(1f)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (schedule.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Timeline is empty", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Add 2 or more songs to start blending tracks on the timeline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = onAddSong) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add First Song")
                }
            }
        } else {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Timeline · Tap ruler to seek, clip to edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatDuration(totalDurationMs), style = MaterialTheme.typography.labelSmall, color = primaryColor)
                }

                Spacer(Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(timelineWidthDp)
                            .height(146.dp),
                    ) {
                        // Interactive Time Ruler + Overlap Zones + Waveform Canvas
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(totalDurationMs, timelineWidthPx) {
                                    detectTapGestures { offset ->
                                        if (totalDurationMs > 0L) {
                                            val frac = (offset.x / timelineWidthPx).coerceIn(0f, 1f)
                                            onSeekTimeline((frac * totalDurationMs).toLong())
                                        }
                                    }
                                },
                        ) {
                            val rulerH = 22.dp.toPx()
                            val laneTopA = rulerH + 6.dp.toPx()
                            val laneH = 52.dp.toPx()
                            val laneGap = 8.dp.toPx()
                            val laneTopB = laneTopA + laneH + laneGap

                            // Time ruler ticks every 15s
                            val totalSecInt = (totalDurationMs / 1000L).toInt().coerceAtLeast(15)
                            for (sec in 0..totalSecInt step 15) {
                                val x = (sec * 1000f / totalDurationMs.coerceAtLeast(1L).toFloat()) * size.width
                                drawLine(
                                    color = outlineColor,
                                    start = Offset(x, 6.dp.toPx()),
                                    end = Offset(x, size.height),
                                    strokeWidth = 0.8.dp.toPx(),
                                )
                            }

                            // Highlight overlap/crossfade bridge regions
                            for (slot in schedule) {
                                if (slot.overlapNextMs > 0L) {
                                    val ovStart = slot.timelineEndMs - slot.overlapNextMs
                                    val x1 = (ovStart.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat()) * size.width
                                    val x2 = (slot.timelineEndMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat()) * size.width
                                    drawRoundRect(
                                        color = primaryColor.copy(alpha = 0.14f),
                                        topLeft = Offset(x1, laneTopA),
                                        size = Size((x2 - x1).coerceAtLeast(2f), laneH * 2 + laneGap),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                    )
                                }
                            }

                            // Draw stylized waveform bars inside each clip block
                            for (slot in schedule) {
                                val isLaneA = slot.index % 2 == 0
                                val topY = if (isLaneA) laneTopA else laneTopB
                                val xStart = (slot.timelineStartMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat()) * size.width
                                val xEnd = (slot.timelineEndMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat()) * size.width
                                val blockW = (xEnd - xStart).coerceAtLeast(12f)
                                val barColor = if (isLaneA) primaryColor else tertiaryColor

                                val barStep = 4.dp.toPx()
                                val barCount = (blockW / barStep).toInt().coerceIn(3, 160)
                                val seed = (slot.track.id % 97L).toDouble() + 1.0
                                for (b in 0 until barCount) {
                                    val bx = xStart + 4.dp.toPx() + b * barStep
                                    if (bx > xEnd - 4.dp.toPx()) break
                                    val wave = 0.25f + 0.55f * abs(sin(b * 0.42 + seed)).toFloat()
                                    val bh = (laneH * 0.55f) * wave
                                    val by = topY + laneH - 6.dp.toPx() - bh
                                    drawLine(
                                        color = barColor.copy(alpha = 0.35f),
                                        start = Offset(bx, by),
                                        end = Offset(bx, topY + laneH - 6.dp.toPx()),
                                        strokeWidth = 2.dp.toPx(),
                                    )
                                }
                            }
                        }

                        // Clickable Clip Overlay Blocks on Lane A & Lane B
                        for (slot in schedule) {
                            val isLaneA = slot.index % 2 == 0
                            val isSelected = slot.clip.id == selectedClipId
                            val startDp = timelineWidthDp * (slot.timelineStartMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat())
                            val widthDp = (timelineWidthDp * (slot.playDurationMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat()))
                                .coerceAtLeast(48.dp)
                            val topDp = if (isLaneA) 28.dp else 88.dp

                            val bg = if (isLaneA) primaryContainer.copy(alpha = 0.55f) else tertiaryContainer.copy(alpha = 0.55f)
                            val borderColor = when {
                                isSelected -> onSurface
                                isLaneA -> primaryColor.copy(alpha = 0.55f)
                                else -> tertiaryColor.copy(alpha = 0.55f)
                            }

                            Box(
                                modifier = Modifier
                                    .offset(x = startDp, y = topDp)
                                    .width(widthDp)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { onSelectClip(slot.clip.id) }
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                            ) {
                                Column {
                                    Text(
                                        text = "${slot.index + 1}. ${slot.track.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val speedTag = if (abs(slot.clip.speed - 1f) > 0.02f) {
                                        " · ${PlaybackSpeedPresets.format(slot.clip.speed)}"
                                    } else ""
                                    Text(
                                        text = "${formatDuration(slot.playDurationMs)}$speedTag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        // Vertical Playhead Indicator Line
                        val playheadFrac = if (totalDurationMs > 0L) {
                            (playheadMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val playheadX = timelineWidthDp * playheadFrac
                        Box(
                            modifier = Modifier
                                .offset(x = playheadX - 1.dp, y = 2.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(primaryColor),
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = playheadX - 5.dp, y = 0.dp)
                                .size(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(primaryColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipInspectorPanel(
    slot: ScheduledRemixClip,
    totalClips: Int,
    nextSlot: ScheduledRemixClip?,
    activeTab: InspectorTab,
    onUpdateClip: ((RemixClip) -> RemixClip) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit,
    onPreviewTransition: () -> Unit,
) {
    val clip = slot.clip
    val track = slot.track
    val trackDur = track.durationMs.coerceAtLeast(2_000L)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Selected Clip Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AlbumArt(
                    albumId = track.albumId,
                    size = 42.dp,
                    iconSize = 18.dp,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clip ${slot.index + 1} · ${track.title}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.artist} · Plays ${formatDuration(slot.playDurationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activeTab) {
                InspectorTab.TRIM -> {
                    val startFrac = (slot.resolvedStartMs.toFloat() / trackDur.toFloat()).coerceIn(0f, 0.96f)
                    val endFrac = (slot.resolvedEndMs.toFloat() / trackDur.toFloat()).coerceIn((startFrac + 0.02f).coerceAtMost(1f), 1f)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Cue In: ${formatDuration(slot.resolvedStartMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("Cue Out: ${formatDuration(slot.resolvedEndMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        RangeSlider(
                            value = startFrac..endFrac,
                            onValueChange = { range ->
                                val newStart = (range.start * trackDur).toLong()
                                val newEnd = (range.endInclusive * trackDur).toLong().coerceAtLeast(newStart + 2_000L)
                                onUpdateClip { it.copy(startMs = newStart, endMs = newEnd.coerceAtMost(trackDur)) }
                            },
                            valueRange = 0f..1f,
                        )
                    }

                    // CapCut Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onSplit,
                            enabled = slot.resolvedEndMs - slot.resolvedStartMs >= 4_000L,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Split", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onDuplicate,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Duplicate", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = { onUpdateClip { it.copy(startMs = 0L, endMs = trackDur) } },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Full", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onMoveLeft,
                            enabled = slot.index > 0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Move Left", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onMoveRight,
                            enabled = slot.index < totalClips - 1,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Move Right", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalIconButton(onClick = onRemove) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove clip",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                InspectorTab.TRANSITION -> {
                    if (nextSlot == null) {
                        Text(
                            text = "This is the final clip in the mix. Add another song after it to configure an outgoing transition.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Transition into Clip ${nextSlot.index + 1} (${nextSlot.track.title})",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        val styles = TransitionStyle.entries
                        FluidSegmentedBar(
                            items = styles,
                            selectedIndex = styles.indexOf(clip.transitionStyle),
                            onSelect = { idx -> onUpdateClip { it.copy(transitionStyle = styles[idx]) } },
                            height = 44.dp,
                            cornerRadius = 22.dp,
                        ) { style, _, tint ->
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                maxLines = 1,
                            )
                        }

                        Text(
                            text = stringResource(clip.transitionStyle.subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Overlap Duration", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "%.1fs".format(clip.crossfadeNextMs / 1000f),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = (clip.crossfadeNextMs / 1000f).coerceIn(0f, 16f),
                                onValueChange = { secs ->
                                    val snappedMs = ((secs * 2f).roundToInt() * 500L).coerceIn(0L, 16_000L)
                                    onUpdateClip { it.copy(crossfadeNextMs = snappedMs) }
                                },
                                valueRange = 0f..16f,
                            )
                        }

                        FilledTonalButton(
                            onClick = onPreviewTransition,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(painterResource(R.drawable.ic_smooth_mix), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Preview This Transition Live")
                        }
                    }
                }

                InspectorTab.AUDIO -> {
                    val presets = PlaybackSpeedPresets.values
                    val speedIdx = presets.indexOfFirst { abs(clip.speed - it) < 0.03f }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Clip Speed", style = MaterialTheme.typography.titleSmall)
                            Text(
                                PlaybackSpeedPresets.format(clip.speed),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        FluidSegmentedBar(
                            items = presets,
                            selectedIndex = speedIdx,
                            onSelect = { idx -> onUpdateClip { it.copy(speed = presets[idx]) } },
                            height = 42.dp,
                            cornerRadius = 21.dp,
                        ) { preset, _, tint ->
                            Text(
                                text = PlaybackSpeedPresets.format(preset),
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Pitch", style = MaterialTheme.typography.titleSmall)
                            Text(
                                PlaybackSpeedPresets.format(clip.pitch),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = clip.pitch.coerceIn(0.5f, 2.0f),
                            onValueChange = { raw ->
                                val snapped = (raw * 20f).roundToInt() / 20f
                                onUpdateClip { it.copy(pitch = snapped) }
                            },
                            valueRange = 0.5f..2.0f,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Clip Gain", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${(clip.volume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = clip.volume.coerceIn(0.2f, 1.5f),
                            onValueChange = { raw ->
                                val snapped = (raw * 20f).roundToInt() / 20f
                                onUpdateClip { it.copy(volume = snapped) }
                            },
                            valueRange = 0.2f..1.5f,
                        )
                    }

                    TextButton(
                        onClick = { onUpdateClip { it.copy(speed = 1f, pitch = 1f, volume = 1f) } },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Reset Clip Audio")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSongToRemixDialog(
    tracks: List<Track>,
    onAddTrack: (Track) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(tracks, query) {
        if (query.isBlank()) tracks
        else tracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Songs to Timeline", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter tracks…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (filtered.isEmpty()) {
                    Text("No tracks found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(320.dp),
                    ) {
                        items(filtered, key = { it.id }) { track ->
                            Surface(
                                onClick = { onAddTrack(track) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AlbumArt(
                                        albumId = track.albumId,
                                        size = 36.dp,
                                        iconSize = 16.dp,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${track.artist} · ${formatDuration(track.durationMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    Icon(
                                        painter = painterResource(R.drawable.ic_add),
                                        contentDescription = "Add",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
