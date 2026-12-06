package com.shidda.app.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
/**
 * Phase 3 — routine detail / day editor.
 * Days and their exercises are edited here, in the SAVED template.
 * Starting a day copies it into a session; the session never writes
 * back unless the user explicitly chooses so on the summary screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDetailScreen(
    viewModel: RoutineDetailViewModel,
    onBack: () -> Unit,
    onStartDay: (routineId: Long, dayId: Long, dayName: String) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var newDayName by remember { mutableStateOf("") }
    var pickerDayId by remember { mutableStateOf<Long?>(null) }
    var targetSets by remember { mutableStateOf("3") }
    var targetReps by remember { mutableStateOf("10") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.detail?.routine?.nameAr ?: "تفاصيل الجدول") },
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
        val detail = state.detail
        if (detail == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text("الجدول غير موجود.")
                OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) { Text("رجوع") }
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newDayName,
                    onValueChange = { newDayName = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("اسم يوم جديد… (مثلاً Push)") },
                    singleLine = true,
                )
                IconButton(onClick = {
                    viewModel.addDay(newDayName)
                    newDayName = ""
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "إضافة يوم")
                }
            }
            if (detail.days.isEmpty()) {
                Text("أضف أول يوم للجدول، ثم أضف تمارينه.")
            }
            detail.days.forEach { dayDetail ->
                val day = dayDetail.day
                Text(day.nameAr, style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onStartDay(detail.routine.id, day.id, day.nameAr) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(" ابدأ هذا اليوم")
                    }
                    OutlinedButton(onClick = { pickerDayId = day.id }) { Text("إضافة تمرين") }
                    IconButton(onClick = { viewModel.deleteDay(day.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف اليوم")
                    }
                }
                if (dayDetail.exercises.isEmpty()) {
                    Text("لا توجد تمارين في هذا اليوم بعد.", style = MaterialTheme.typography.bodyMedium)
                }
                dayDetail.exercises.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                state.exerciseNames[item.exerciseId] ?: "تمرين",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                "هدف: ${item.targetSets ?: 3} مجموعات × ${item.targetRepsMin ?: 10} عدة" +
                                    (item.restSeconds?.let { " — راحة ${it}ث" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row {
                            IconButton(onClick = { viewModel.moveDayExercise(day.id, item, true) }) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى")
                            }
                            IconButton(onClick = { viewModel.moveDayExercise(day.id, item, false) }) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل")
                            }
                            IconButton(onClick = { viewModel.removeExerciseFromDay(item.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف من اليوم")
                            }
                        }
                    }
                }
            }
        }

        // One dialog: target sets/reps on top, exercise list below.
        // Tapping an exercise adds it with those targets and closes.
        pickerDayId?.let { dayId ->
            var pickedSets by remember { mutableStateOf(targetSets) }
            var pickedReps by remember { mutableStateOf(targetReps) }
            AlertDialog(
                onDismissRequest = { pickerDayId = null },
                title = { Text("إضافة تمرين لليوم") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = pickedSets,
                                onValueChange = { pickedSets = it.filter { c -> c.isDigit() }.take(2) },
                                modifier = Modifier.weight(1f),
                                label = { Text("مجموعات") },
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = pickedReps,
                                onValueChange = { pickedReps = it.filter { c -> c.isDigit() }.take(3) },
                                modifier = Modifier.weight(1f),
                                label = { Text("عدات") },
                                singleLine = true,
                            )
                        }
                        if (state.activeExercises.isEmpty()) {
                            Text("لا توجد تمارين نشطة — أضف تمرينًا من المكتبة أولًا.")
                        } else {
                            androidx.compose.foundation.lazy.LazyColumn(
                                modifier = Modifier.fillMaxWidth().height(300.dp),
                            ) {
                                items(state.activeExercises.size) { index ->
                                    val exercise = state.activeExercises[index]
                                    androidx.compose.material3.ListItem(
                                        headlineContent = { Text(exercise.nameAr) },
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            targetSets = pickedSets
                                            targetReps = pickedReps
                                            viewModel.addExerciseToDay(
                                                dayId, exercise.id,
                                                pickedSets.toIntOrNull() ?: 3,
                                                pickedReps.toIntOrNull() ?: 10,
                                            )
                                            pickerDayId = null
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { pickerDayId = null }) { Text("إلغاء") }
                },
            )
        }
    }
}
