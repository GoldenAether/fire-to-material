package com.aether.materialyoutv.phone.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aether.materialyoutv.phone.PhoneViewModel
import com.aether.materialyoutv.phone.R
import com.aether.materialyoutv.phone.net.TvApp
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun CompanionApp(vm: PhoneViewModel) {
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (vm.connected == null) DiscoveryScreen(vm) else ControlScreen(vm)
        }
    }
}

// ============================================================================ discovery

@Composable
private fun DiscoveryScreen(vm: PhoneViewModel) {
    var manualHost by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        if (vm.connecting) LinearProgressIndicator(Modifier.fillMaxWidth())

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Find your Fire TV", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.size(4.dp))
                Text(
                    "Keep Material You TV open on the TV and put both devices on the same Wi-Fi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (vm.discovered.isEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text("Searching the network…")
                    }
                }
            }

            items(vm.discovered, key = { it.name }) { tv ->
                ElevatedCard(onClick = { vm.connect(tv) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tv.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${tv.host}:${tv.port}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { OutlinedButton(onClick = vm::rescan) { Text("Rescan") } }

            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Nothing showing up? Enter the TV’s IP address.", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = manualHost,
                        onValueChange = { manualHost = it },
                        singleLine = true,
                        label = { Text("e.g. 192.168.1.50") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = { vm.connectManual(manualHost) },
                        enabled = manualHost.isNotBlank() && !vm.connecting,
                    ) { Text("Connect") }
                }
            }
        }
    }
}

// ============================================================================ control

@Composable
private fun ControlScreen(vm: PhoneViewModel) {
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Connected to",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(vm.connected?.name.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = vm::disconnect) { Text("Change TV") }
        }

        if (vm.busy != null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Spacer(Modifier.size(4.dp))
        }

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Wallpaper") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Favorites") })
        }

        when (tab) {
            0 -> WallpaperTab(vm)
            else -> FavoritesTab(vm)
        }
    }
}

@Composable
private fun WallpaperTab(vm: PhoneViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onPhotoPicked(uri)
    }
    val photo = vm.photo

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    "Pick a photo to preview it at TV proportions",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Choose photo") }

            Button(
                onClick = vm::uploadWallpaper,
                enabled = photo != null && vm.busy == null,
            ) { Text("Send to TV") }
        }

        Text(
            "The TV fills its 16:9 screen with the photo (cropping if needed) and re-themes the " +
                "launcher from its colours. Landscape photos work best.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FavoritesTab(vm: PhoneViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        vm.moveFavorite(from.key, to.key)
    }

    Column(Modifier.fillMaxSize()) {
        if (vm.favorites.isEmpty()) {
            Text(
                "No favorites yet. Add apps and they appear in the TV’s Favorites row.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            Text(
                "Hold the ≡ handle and drag to reorder. Changes sync to the TV when you let go.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.favorites, key = { it.packageName }) { app ->
                ReorderableItem(reorderState, key = app.packageName) { isDragging ->
                    val elevation by animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "dragElevation")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        shadowElevation = elevation,
                    ) {
                        Row(
                            Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = vm.iconUrl(app.packageName),
                                contentDescription = null,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                app.label,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            IconButton(onClick = { vm.launchOnTv(app) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Open on TV")
                            }
                            IconButton(onClick = { vm.removeFavorite(app) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove from favorites")
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_drag_handle),
                                contentDescription = "Drag to reorder",
                                modifier = Modifier
                                    .draggableHandle(onDragStopped = { vm.commitFavorites() })
                                    .padding(12.dp),
                            )
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add apps")
            }
        }
    }

    if (showAdd) {
        AddAppsDialog(
            candidates = vm.apps.filter { app -> vm.favorites.none { it.packageName == app.packageName } },
            iconUrl = vm::iconUrl,
            onPick = vm::addFavorite,
            onDismiss = { showAdd = false },
        )
    }
}

@Composable
private fun AddAppsDialog(
    candidates: List<TvApp>,
    iconUrl: (String) -> String?,
    onPick: (TvApp) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add apps") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        text = {
            if (candidates.isEmpty()) {
                Text("Every app on the TV is already a favorite.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(candidates, key = { it.packageName }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(app) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = iconUrl(app.packageName),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
    )
}
