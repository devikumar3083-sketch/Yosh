package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ComicIssue
import com.example.model.ComicStyle
import com.example.ui.components.ComicInkCard
import com.example.ui.components.HalftonePaperBackground
import com.example.ui.components.InkBadge
import com.example.ui.theme.BangersFontFamily
import com.example.ui.theme.HalftoneCobalt
import com.example.ui.theme.SuccessForest
import com.example.ui.theme.SuccessForestSoft
import com.example.ui.theme.SunlitMustard
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun LibraryScreen(
    comics: List<ComicIssue>,
    searchQuery: String,
    styleFilter: ComicStyle?,
    onSearchChange: (String) -> Unit,
    onStyleFilterChange: (ComicStyle?) -> Unit,
    onOpenComic: (Long) -> Unit,
    onDeleteComic: (Long) -> Unit,
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<ComicIssue?>(null) }

    val filteredComics by remember(comics, searchQuery, styleFilter) {
        derivedStateOf {
            comics.filter { issue ->
                val matchesStyle = styleFilter == null || issue.style == styleFilter
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    issue.title.lowercase().contains(q) ||
                    issue.subtitle.lowercase().contains(q) ||
                    issue.sourceName.lowercase().contains(q)
                matchesStyle && matchesQuery
            }
        }
    }

    HalftonePaperBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_title).uppercase(),
                        fontFamily = BangersFontFamily,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    InkBadge(
                        text = "${comics.size}",
                        containerColor = SunlitMustard,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                }
            }

            if (comics.isEmpty()) {
                LibraryEmptyState(
                    onGoToStudio = onGoToStudio,
                    modifier = Modifier.weight(1f)
                )
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.library_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = styleFilter == null,
                        onClick = { onStyleFilterChange(null) },
                        label = { Text("All") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("filter_all_chip")
                    )
                    ComicStyle.entries.forEach { style ->
                        FilterChip(
                            selected = styleFilter == style,
                            onClick = { onStyleFilterChange(if (styleFilter == style) null else style) },
                            label = { Text(style.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_${style.id}_chip")
                        )
                    }
                }

                if (filteredComics.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No issues match your filter.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val columns = if (maxWidth >= 600.dp) 2 else 1
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredComics, key = { it.id }) { issue ->
                                ComicShelfCard(
                                    issue = issue,
                                    onOpen = { onOpenComic(issue.id) },
                                    onDelete = { pendingDelete = issue }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { issue ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = {
                Text("\"${issue.title}\" — ${stringResource(R.string.library_delete_body)}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteComic(issue.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_issue_button")
                ) {
                    Text(stringResource(R.string.library_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.studio_cancel))
                }
            }
        )
    }
}

@Composable
private fun ComicShelfCard(
    issue: ComicIssue,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val coverPath = issue.panels.firstOrNull { !it.imagePath.isNullOrBlank() }?.imagePath
    val inkedCount = issue.panels.count { !it.imagePath.isNullOrBlank() }
    val dateLabel = remember(issue.createdAt) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(issue.createdAt))
    }

    ComicInkCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("comic_card_${issue.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cover thumbnail
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (coverPath != null) {
                    AsyncImage(
                        model = File(coverPath),
                        contentDescription = "Cover art for ${issue.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${issue.panels.size}P",
                            fontFamily = BangersFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InkBadge(
                        text = issue.style.label,
                        containerColor = HalftoneCobalt,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                    InkBadge(
                        text = "$inkedCount/${issue.panels.size} inked",
                        containerColor = if (inkedCount == issue.panels.size && issue.panels.isNotEmpty()) {
                            SuccessForestSoft
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        contentColor = if (inkedCount == issue.panels.size && issue.panels.isNotEmpty()) {
                            SuccessForest
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = issue.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${issue.sourceType.badge} • ${issue.sourceName} • $dateLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_comic_${issue.id}_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete ${issue.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_library_1798560704697)
    } else {
        null
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ComicInkCard(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            AsyncImage(
                model = R.drawable.img_empty_library_1798560704697,
                contentDescription = stringResource(R.string.library_empty_desc),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.library_empty_title).uppercase(),
            fontFamily = BangersFontFamily,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onGoToStudio,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .heightIn(min = 50.dp)
                .testTag("empty_open_studio_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.library_empty_cta),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
