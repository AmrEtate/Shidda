package com.shidda.app.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Phase 3 — saved routines list + free workout entry point.
 * A routine is a template (e.g. Push Pull Legs). Tapping a routine
 * opens its days; the free-workout button starts a session with no
 * template at all.
 */
@Composable
fun RoutinesScreen(
    viewModel: RoutinesViewModel,
    onOpenRoutine: (Long) -> Unit,
    onStartFreeWorkout: () -> Unit,
    onResumeSession: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var newName by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(Unit) { viewModel.refreshActiveSession() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartFreeWorkout,
                containerColor = MaterialTheme.colorScheme.primary,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "جلسة حرة")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("الجداول", style = MaterialTheme.typography.headlineMedium)
            // Phase 4 (point 3) — visible fallback for the auto-resume:
            // if an unfinished session exists, offer to jump back in.
            state.activeSession?.let { active ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("لديك جلسة نشطة غير مكتملة", style = MaterialTheme.typography.titleMedium)
                            Text(active.title, style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = { onResumeSession(active.id) }) { Text("استئناف") }
                    }
                }
            }
            Button(onClick = onStartFreeWorkout, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(" ابدأ جلسة حرة — بدون جدول")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("اسم جدول جديد…") },
                    singleLine = true,
                )
                IconButton(onClick = {
                    viewModel.createRoutine(newName)
                    newName = ""
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "إنشاء جدول")
                }
            }
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 32.dp))
            } else if (state.routines.isEmpty()) {
                Text(
                    "لا توجد جداول بعد — أنشئ أول جدول (مثلاً Push Pull Legs)، أو ابدأ جلسة حرة.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 16.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.routines, key = { it.id }) { routine ->
                        Card(
                            onClick = { onOpenRoutine(routine.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(routine.nameAr, style = MaterialTheme.typography.titleLarge)
                                    if (routine.description.isNotBlank()) {
                                        Text(routine.description, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteRoutine(routine.id, routine.nameAr) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف الجدول")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
