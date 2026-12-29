package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ComicIssue
import com.example.model.ComicPanel
import com.example.model.DialogueLine
import com.example.ui.ReaderActivityState
import com.example.ui.components.ComicInkCard
import com.example.ui.components.ComicShimmerBox
import com.example.ui.components.HalftonePaperBackground
import com.example.ui.components.InkBadge
import com.example.ui.theme.BangersFontFamily
import com.example.ui.theme.CaptionCream
import com.example.ui.theme.CaptionCreamBorder
import com.example.ui.theme.ComicNeueFontFamily
import com.example.ui.theme.HalftoneCobalt
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.ShoutFill
import com.example.ui.theme.SunlitMustard
import com.example.ui.theme.ThoughtCloud
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComicReaderScreen(
    issue: ComicIssue?,
    activity: ReaderActivityState,
    onBack: () -> Unit,
    onInkRemaining: () -> Unit,
    onRegeneratePanel: (ComicPanel) -> Unit,
    onSavePanelEdits: (ComicPanel, Boolean) -> Unit,
    onSharePage: (ComicIssue) -> Unit,
    onShareScript: (ComicIssue) -> Unit,
    modifier: Modifier = Modifier
) {
    var pageMode by rememberSaveable { mutableStateOf(true) }
    var showShareMenu by remember { mutableStateOf(false) }
    var showCast by rememberSaveable { mutableStateOf(false) }
    var editingPanel by remember { mutableStateOf<ComicPanel?>(null) }

    HalftonePaperBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = issue?.title?.uppercase() ?: "LOADING…",
                        fontFamily = BangersFontFamily,
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { pageMode = !pageMode },
                        modifier = Modifier.testTag("reader_toggle_layout_button")
                    ) {
                        Icon(
                            imageVector = if (pageMode) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                            contentDescription = if (pageMode) "Switch to strip view" else "Switch to page grid view"
                        )
                    }
                    if (issue != null) {
                        Box {
                            IconButton(
                                onClick = { showShareMenu = true },
                                enabled = !activity.isExporting,
                                modifier = Modifier.testTag("reader_share_button")
                            ) {
                                if (activity.isExporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share comic"
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showShareMenu,
                                onDismissRequest = { showShareMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reader_share_page)) },
                                    leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                                    onClick = {
                                        showShareMenu = false
                                        onSharePage(issue)
                                    },
                                    modifier = Modifier.testTag("share_page_option")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reader_share_script)) },
                                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                    onClick = {
                                        showShareMenu = false
                                        onShareScript(issue)
                                    },
                                    modifier = Modifier.testTag("share_script_option")
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                )
            )

            if (issue == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val pendingCount = issue.panels.count { it.imagePath.isNullOrBlank() }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Comic Masthead
                    item(key = "masthead") {
                        ComicMasthead(
                            issue = issue,
                            showCast = showCast,
                            onToggleCast = { showCast = !showCast }
                        )
                    }

                    // Active Batch Inking Progress or CTA to Ink Remaining
                    if (activity.isBatchInking || pendingCount > 0) {
                        item(key = "ink_bar") {
                            InkingControlBanner(
                                pendingCount = pendingCount,
                                totalCount = issue.panels.size,
                                activity = activity,
                                onInkRemaining = onInkRemaining
                            )
                        }
                    }

                    // Comic Panels (Grid Page vs Vertical Strip)
                    if (pageMode && issue.panels.size >= 4) {
                        val rows = issue.panels.chunked(2)
                        items(rows, key = { row -> row.joinToString("-") { it.id.toString() } }) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                row.forEach { panel ->
                                    ComicPanelCard(
                                        panel = panel,
                                        compact = true,
                                        isGenerating = panel.id in activity.generatingPanelIds,
                                        onEdit = { editingPanel = panel },
                                        onRegenerate = { onRegeneratePanel(panel) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(issue.panels, key = { it.id }) { panel ->
                            ComicPanelCard(
                                panel = panel,
                                compact = false,
                                isGenerating = panel.id in activity.generatingPanelIds,
                                onEdit = { editingPanel = panel },
                                onRegenerate = { onRegeneratePanel(panel) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 640.dp)
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    editingPanel?.let { panel ->
        EditPanelSheet(
            panel = panel,
            onDismiss = { editingPanel = null },
            onSave = { updated, regenerate ->
                onSavePanelEdits(updated, regenerate)
                editingPanel = null
            }
        )
    }
}

@Composable
private fun ComicMasthead(
    issue: ComicIssue,
    showCast: Boolean,
    onToggleCast: () -> Unit
) {
    ComicInkCard(
        modifier = Modifier.fillMaxWidth(),
        shadowOffset = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InkBadge(
                    text = issue.genre,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                InkBadge(
                    text = issue.style.label,
                    containerColor = HalftoneCobalt,
                    contentColor = Color.White
                )
                InkBadge(
                    text = issue.sourceType.badge,
                    containerColor = SunlitMustard,
                    contentColor = ObsidianInk
                )
            }
            Text(
                text = issue.title.uppercase(),
                fontFamily = BangersFontFamily,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (issue.subtitle.isNotBlank()) {
                Text(
                    text = issue.subtitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (issue.summary.isNotBlank()) {
                Text(
                    text = issue.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }

            if (issue.characters.isNotEmpty()) {
                Surface(
                    onClick = onToggleCast,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("toggle_cast_guide_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.reader_characters_heading)} (${issue.characters.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Icon(
                            imageVector = if (showCast) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showCast) "Hide cast" else "Show cast"
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showCast,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        issue.characters.forEach { character ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${character.name} — ${character.role}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = character.visualDescription,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InkingControlBanner(
    pendingCount: Int,
    totalCount: Int,
    activity: ReaderActivityState,
    onInkRemaining: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (activity.isBatchInking) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = activity.batchStatusText ?: stringResource(R.string.reader_inking_hint),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                LinearProgressIndicator(
                    progress = {
                        if (totalCount > 0) ((totalCount - pendingCount).toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$pendingCount panel${if (pendingCount == 1) "" else "s"} ready to ink",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "AI art takes ~30–60s per panel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onInkRemaining,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ink_remaining_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (pendingCount == totalCount) "Ink All" else "Retry ($pendingCount)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ComicPanelCard(
    panel: ComicPanel,
    compact: Boolean,
    isGenerating: Boolean,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    ComicInkCard(
        modifier = modifier.testTag("comic_panel_${panel.panelNumber}"),
        shadowOffset = if (compact) 2.dp else 4.dp,
        cornerRadius = 10.dp,
        borderWidth = 2.dp
    ) {
        // Artwork Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            when {
                isGenerating -> {
                    ComicShimmerBox(
                        label = if (compact) "Inking…" else stringResource(R.string.reader_inking_hint),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                !panel.imagePath.isNullOrBlank() -> {
                    AsyncImage(
                        model = File(panel.imagePath),
                        contentDescription = "Panel ${panel.panelNumber}: ${panel.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                !panel.artError.isNullOrBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                            .padding(if (compact) 10.dp else 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(if (compact) 24.dp else 32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = panel.artError,
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            maxLines = if (compact) 4 else 6,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRegenerate,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("retry_panel_${panel.panelNumber}_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.reader_retry_art),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onRegenerate)
                            .padding(if (compact) 10.dp else 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (compact) 26.dp else 36.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.reader_no_art_yet),
                            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap to illustrate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Panel Number Stamp (top-left)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(ObsidianInk)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${panel.panelNumber}",
                    fontFamily = BangersFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }

            // SFX Comic Burst (top-right)
            if (panel.sfx.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ShoutFill,
                    border = BorderStroke(1.5.dp, ObsidianInk),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .rotate(4f)
                ) {
                    Text(
                        text = panel.sfx.uppercase(),
                        fontFamily = BangersFontFamily,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
            }
        }

        // Ink separator
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.colorScheme.outline)
        )

        // Caption, Dialogue Bubbles & Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (panel.caption.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = CaptionCream,
                    border = BorderStroke(1.25.dp, CaptionCreamBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = panel.caption,
                        fontFamily = ComicNeueFontFamily,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        color = ObsidianInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            panel.dialogue.forEach { line ->
                SpeechBubble(line = line, compact = compact)
            }

            // Action row (accessible 48dp targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = panel.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_panel_${panel.panelNumber}_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit panel ${panel.panelNumber}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRegenerate,
                        enabled = !isGenerating,
                        modifier = Modifier.testTag("regen_panel_${panel.panelNumber}_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Regenerate art for panel ${panel.panelNumber}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeechBubble(
    line: DialogueLine,
    compact: Boolean
) {
    val bgColor = when (line.style) {
        "thought" -> ThoughtCloud
        "shout" -> ShoutFill
        else -> Color.White
    }
    val shape = when (line.style) {
        "thought" -> RoundedCornerShape(16.dp)
        "shout" -> RoundedCornerShape(4.dp)
        else -> RoundedCornerShape(12.dp)
    }
    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (line.style == "shout") 2.dp else 1.25.dp, ObsidianInk),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            if (line.speaker.isNotBlank()) {
                val styleTag = when (line.style) {
                    "thought" -> " (thinks)"
                    "shout" -> "!"
                    else -> ""
                }
                Text(
                    text = "${line.speaker.uppercase()}$styleTag",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = line.text,
                fontFamily = ComicNeueFontFamily,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                fontStyle = if (line.style == "thought") FontStyle.Italic else FontStyle.Normal,
                color = ObsidianInk
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPanelSheet(
    panel: ComicPanel,
    onDismiss: () -> Unit,
    onSave: (ComicPanel, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(panel.id) { mutableStateOf(panel.title) }
    var caption by remember(panel.id) { mutableStateOf(panel.caption) }
    var sfx by remember(panel.id) { mutableStateOf(panel.sfx) }
    var scenePrompt by remember(panel.id) { mutableStateOf(panel.scenePrompt) }
    val dialogueItems = remember(panel.id) {
        mutableStateListOf<DialogueLine>().apply { addAll(panel.dialogue) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "EDIT PANEL ${panel.panelNumber}",
                fontFamily = BangersFontFamily,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Beat label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text("Narrator caption") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sfx,
                onValueChange = { sfx = it },
                label = { Text("Sound effect (optional)") },
                placeholder = { Text("e.g. WHOOSH!") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (dialogueItems.isNotEmpty()) {
                Text("Dialogue", style = MaterialTheme.typography.titleMedium)
                dialogueItems.forEachIndexed { idx, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = line.speaker,
                            onValueChange = { dialogueItems[idx] = line.copy(speaker = it) },
                            label = { Text("Speaker") },
                            singleLine = true,
                            modifier = Modifier.weight(0.38f)
                        )
                        OutlinedTextField(
                            value = line.text,
                            onValueChange = { dialogueItems[idx] = line.copy(text = it) },
                            label = { Text("Line") },
                            maxLines = 3,
                            modifier = Modifier.weight(0.62f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = scenePrompt,
                onValueChange = { scenePrompt = it },
                label = { Text("Artwork scene prompt") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val updated = panel.copy(
                            title = title.trim(),
                            caption = caption.trim(),
                            sfx = sfx.trim(),
                            scenePrompt = scenePrompt.trim(),
                            dialogue = dialogueItems.filter { it.text.isNotBlank() }
                        )
                        onSave(updated, false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("edit_panel_save_button")
                ) {
                    Text(stringResource(R.string.reader_save))
                }
                Button(
                    onClick = {
                        val updated = panel.copy(
                            title = title.trim(),
                            caption = caption.trim(),
                            sfx = sfx.trim(),
                            scenePrompt = scenePrompt.trim(),
                            dialogue = dialogueItems.filter { it.text.isNotBlank() }
                        )
                        onSave(updated, true)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("edit_panel_save_regen_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save & Redraw")
                }
            }
        }
    }
}
