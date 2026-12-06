package com.shidda.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shidda.app.data.db.Exercise
import com.shidda.app.data.db.ExerciseStatus

/**
 * Phase 2 — Exercise library.
 * Three tabs: النشطة / المؤرشفة / الكل. The Archived tab is the
 * requested section: every archived exercise shows a one-tap
 * "استرجاع" button back to ACTIVE, and archiving never deletes history.
 * Search + muscle filter + equipment filter combine.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onAddExercise: () -> Unit,
    onEditExercise: (Long) -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenMuscleTree: () -> Unit,
    onOpenEquipment: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExercise,
                containerColor = MaterialTheme.colorScheme.primary,
            ) { Icon(Icons.Filled.Add, contentDescription = "إضافة تمرين") }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("مكتبة التمارين", style = MaterialTheme.typography.headlineMedium)
                Row {
                    IconButton(onClick = onOpenMuscleTree) {
                        Icon(Icons.Filled.FitnessCenter, contentDescription = "إدارة العضلات")
                    }
                    IconButton(onClick = onOpenEquipment) {
                        Icon(Icons.Filled.Build, contentDescription = "إدارة المعدات")
                    }
                }
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("ابحث باسم التمرين…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                SegmentedButton(
                    selected = state.tab == LibraryTab.ACTIVE,
                    onClick = { viewModel.setTab(LibraryTab.ACTIVE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                ) { Text("النشطة (${state.activeCount})") }
                SegmentedButton(
                    selected = state.tab == LibraryTab.ARCHIVED,
                    onClick = { viewModel.setTab(LibraryTab.ARCHIVED) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                ) { Text("المؤرشفة (${state.archivedCount})") }
                SegmentedButton(
                    selected = state.tab == LibraryTab.ALL,
                    onClick = { viewModel.setTab(LibraryTab.ALL) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                ) { Text("الكل") }
            }

            if (state.tab == LibraryTab.ARCHIVED) {
                Text(
                    "التمارين المؤرشفة مخفية من الاختيار فقط — سجلها وأوزانها محفوظة، ويمكن استرجاعها بضغطة واحدة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Text("فلتر بالعضلة", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedSubgroupId == null,
                        onClick = { viewModel.setSubgroupFilter(null) },
                        label = { Text("كل العضلات") },
                    )
                }
                items(state.subgroups) { subgroup ->
                    FilterChip(
                        selected = state.selectedSubgroupId == subgroup.id,
                        onClick = {
                            viewModel.setSubgroupFilter(
                                if (state.selectedSubgroupId == subgroup.id) null else subgroup.id,
                            )
                        },
                        label = { Text(subgroup.nameAr) },
                    )
                }
            }

            Text("فلتر بالمعدة", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedEquipmentId == null,
                        onClick = { viewModel.setEquipmentFilter(null) },
                        label = { Text("كل المعدات") },
                    )
                }
                items(state.equipment) { item ->
                    FilterChip(
                        selected = state.selectedEquipmentId == item.id,
                        onClick = {
                            viewModel.setEquipmentFilter(
                                if (state.selectedEquipmentId == item.id) null else item.id,
                            )
                        },
                        label = { Text(item.nameAr) },
                    )
                }
            }

            if (state.selectedSubgroupId != null || state.selectedEquipmentId != null || state.query.isNotBlank()) {
                TextButton(onClick = viewModel::clearFilters) { Text("مسح كل الفلاتر") }
            }

            Spacer(Modifier.height(4.dp))
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 32.dp))
            } else if (state.exercises.isEmpty()) {
                Text(
                    if (state.tab == LibraryTab.ARCHIVED) "لا توجد تمارين مؤرشفة بعد."
                    else "لا توجد تمارين مطابقة — أضف أول تمرين من زر +.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.exercises, key = { it.id }) { exercise ->
                        ExerciseCard(
                            exercise = exercise,
                            primaryNames = state.primaryNames[exercise.id].orEmpty(),
                            onOpen = { onOpenExercise(exercise.id) },
                            onEdit = { onEditExercise(exercise.id) },
                            onArchive = { viewModel.archive(exercise.id, exercise.nameAr) },
                            onRestore = { viewModel.restore(exercise.id, exercise.nameAr) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    exercise: Exercise,
    primaryNames: List<String>,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    val archived = exercise.status == ExerciseStatus.ARCHIVED
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(exercise.nameAr, style = MaterialTheme.typography.titleLarge)
                if (archived) {
                    AssistChip(onClick = {}, label = { Text("مؤرشف") })
                }
            }
            if (primaryNames.isNotEmpty()) {
                Text(
                    "أساسية: ${primaryNames.joinToString("، ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (exercise.notes.isNotBlank()) {
                Text(exercise.notes, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("تعديل") }
                if (archived) {
                    TextButton(onClick = onRestore) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("استرجاع")
                    }
                } else {
                    TextButton(onClick = onArchive) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("أرشفة")
                    }
                }
            }
        }
    }
}
