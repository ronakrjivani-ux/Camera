package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PhotoEntry
import com.example.model.PhotoPreset
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.Charcoal
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.Hairline
import com.example.ui.theme.HighlightCoral
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SoftSilver
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    photos: List<PhotoEntry>,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoEntry) -> Unit,
    onDeletePhoto: (PhotoEntry) -> Unit,
    onImportPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var pendingDelete by remember { mutableStateOf<PhotoEntry?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Obsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("library_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Alabaster,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Alabaster,
                )
                Text(
                    text = stringResource(R.string.library_subtitle_count, photos.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver,
                )
            }

            IconButton(
                onClick = onImportPhoto,
                modifier = Modifier.testTag("library_import_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_import_photo),
                    tint = ApertureAmber,
                )
            }
        }

        if (photos.isEmpty()) {
            LibraryEmptyState(
                onOpenCamera = onBack,
                onImportPhoto = onImportPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(photos, key = { it.id }) { entry ->
                    PhotoContactCard(
                        entry = entry,
                        onOpen = { onOpenPhoto(entry) },
                        onRequestDelete = { pendingDelete = entry },
                    )
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Charcoal,
            titleContentColor = Alabaster,
            textContentColor = SoftSilver,
            title = { Text(stringResource(R.string.library_delete_confirm_title)) },
            text = { Text(stringResource(R.string.library_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePhoto(entry)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_photo_button"),
                ) {
                    Text(stringResource(R.string.library_delete), color = HighlightCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.library_cancel), color = Alabaster)
                }
            },
        )
    }
}

@Composable
private fun PhotoContactCard(
    entry: PhotoEntry,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val dateLabel = remember(entry.createdAt) {
        SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(entry.createdAt))
    }
    val preset = PhotoPreset.fromId(entry.presetId)
    val imageModel = remember(entry.thumbnailPath, entry.rawFilePath) {
        val thumb = File(entry.thumbnailPath)
        if (thumb.exists()) thumb else File(entry.rawFilePath)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Charcoal)
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("library_photo_card_${entry.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 5f)
                .background(Obsidian),
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = stringResource(R.string.cd_photo_thumbnail),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Framing score badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Obsidian.copy(alpha = 0.72f))
                    .border(
                        1.dp,
                        if (entry.framingScore >= 82) EmeraldLock.copy(alpha = 0.65f) else Hairline,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "F${entry.framingScore}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.framingScore >= 82) EmeraldLock else ApertureAmber,
                )
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("delete_photo_${entry.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Obsidian.copy(alpha = 0.66f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_photo),
                        tint = Alabaster.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(preset.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = ApertureAmber,
            )
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
            )
        }
    }
}

@Composable
private fun LibraryEmptyState(
    onOpenCamera: () -> Unit,
    onImportPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_library_1798551017989)
    } else {
        null
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(22.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_library_1798551017989,
                    contentDescription = stringResource(R.string.cd_library_empty_art),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.library_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Alabaster,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.library_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = SoftSilver,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onOpenCamera,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureAmber,
                    contentColor = Obsidian,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("empty_library_camera_button"),
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.library_open_camera), style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onImportPhoto,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Alabaster),
                border = androidx.compose.foundation.BorderStroke(1.dp, Hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_library_import_button"),
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.library_import_photo), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
