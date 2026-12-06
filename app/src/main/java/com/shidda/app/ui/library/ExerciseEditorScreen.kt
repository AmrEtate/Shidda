package com.shidda.app.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.shidda.app.data.photos.ExercisePhotoStore
import java.io.File

/**
 * Phase 2 — Add / edit exercise.
 * Photo: gallery (GetContent) or camera (TakePicture via FileProvider),
 * copied into app-private storage by [ExercisePhotoStore].
 * Muscles: expandable 3-level tree, checkboxes for primary and
 * secondary — a muscle cannot be in both lists at once.
 * Equipment: multi-select chips + an "أخرى" field that saves a custom
 * item and selects it immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditorScreen(
    viewModel: ExerciseEditorViewModel,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val photoStore = remember { ExercisePhotoStore(context) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(state.savedId) {
        if (state.savedId != null) onSaved()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            photoStore.saveFromUri(uri)?.let { viewModel.setImagePath(it) }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success: Boolean ->
        // Phase 3: compress the camera photo (max 1080px, JPEG 80%)
        // before storing its path, like gallery photos.
        if (success) {
            pendingCameraFile?.let { file ->
                viewModel.setImagePath(photoStore.compressInPlace(file) ?: file.absolutePath)
            }
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted: Boolean ->
        if (granted) {
            val file = photoStore.newCameraFile()
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "com.shidda.app.fileprovider", file)
            cameraLauncher.launch(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.exerciseId == 0L) "إضافة تمرين" else "تعديل التمرين") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.nameAr,
                onValueChange = viewModel::setName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("اسم التمرين بالعربية *") },
                singleLine = true,
            )
            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::setNotes,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("ملاحظات شخصية (اختياري)") },
                minLines = 2,
            )

            Text("صورة التمرين (اختياري)", style = MaterialTheme.typography.titleMedium)
            state.imagePath?.let { path ->
                AsyncImage(
                    model = File(path),
                    contentDescription = "صورة التمرين",
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentScale = ContentScale.Crop,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" من المعرض")
                }
                OutlinedButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        val file = photoStore.newCameraFile()
                        pendingCameraFile = file
                        val uri = FileProvider.getUriForFile(context, "com.shidda.app.fileprovider", file)
                        cameraLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" بالكاميرا")
                }
                if (state.imagePath != null) {
                    OutlinedButton(onClick = { viewModel.setImagePath(null) }) { Text("إزالة الصورة") }
                }
            }

            state.tree?.let { tree ->
                Text("العضلات الأساسية * (واحدة أو أكثر)", style = MaterialTheme.typography.titleMedium)
                Text("اختار من الشجرة — العضلة المختارة أساسية لا تظهر ثانوية.", style = MaterialTheme.typography.bodyMedium)
                MuscleTreePicker(
                    tree = tree,
                    selectedPrimary = state.primaryIds,
                    selectedSecondary = state.secondaryIds,
                    onTogglePrimary = viewModel::togglePrimary,
                    onToggleSecondary = viewModel::toggleSecondary,
                )
            }

            Text("المعدات (اختياري — متعدد)", style = MaterialTheme.typography.titleMedium)
            // Chips in a horizontal scrollable row (FlowRow is not in
            // the pinned Compose BOM set used here).
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.equipment.size) { index ->
                    val item = state.equipment[index]
                    FilterChip(
                        selected = item.id in state.equipmentIds,
                        onClick = { viewModel.toggleEquipment(item.id) },
                        label = { Text(item.nameAr) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.customEquipmentName,
                    onValueChange = viewModel::setCustomEquipmentName,
                    modifier = Modifier.weight(1f),
                    label = { Text("معدة أخرى…") },
                    singleLine = true,
                )
                OutlinedButton(onClick = viewModel::addCustomEquipment) { Text("إضافة") }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (state.isSaving) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                else Text("حفظ التمرين", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MuscleTreePicker(
    tree: com.shidda.app.data.repository.MuscleTree,
    selectedPrimary: Set<Long>,
    selectedSecondary: Set<Long>,
    onTogglePrimary: (Long) -> Unit,
    onToggleSecondary: (Long) -> Unit,
) {
    var expandedRegion by remember { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        tree.regions.filter { it.isActive }.forEach { region ->
            val expanded = expandedRegion == region.id
            OutlinedButton(
                onClick = { expandedRegion = if (expanded) null else region.id },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("${if (expanded) "▾" else "▸"} ${region.nameAr}") }
            if (expanded) {
                tree.groupsFor(region.id).filter { it.isActive }.forEach { group ->
                    Text(group.nameAr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
                    tree.subgroupsFor(group.id).filter { it.isActive }.forEach { subgroup ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = subgroup.id in selectedPrimary,
                                onCheckedChange = { onTogglePrimary(subgroup.id) },
                            )
                            Text("أساسية", modifier = Modifier.padding(end = 4.dp))
                            Checkbox(
                                checked = subgroup.id in selectedSecondary,
                                onCheckedChange = { onToggleSecondary(subgroup.id) },
                            )
                            Text("ثانوية", modifier = Modifier.padding(end = 4.dp))
                            Text(subgroup.nameAr, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
