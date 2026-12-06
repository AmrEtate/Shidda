package com.shidda.app.ui.session

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shidda.app.data.db.GymSet
import com.shidda.app.data.db.SessionSource
import com.shidda.app.data.repository.SessionExerciseSummary
import com.shidda.app.domain.RestTimer
import com.shidda.app.service.timer.RestTimerService

/**
 * Phase 3 — live session + summary.
 *
 * Active view: exercises in session order (reorder / remove here does
 * NOT touch the routine), each with its sets — weight (kg) and reps,
 * a done checkbox, add / delete set. Basic entry only; Phase 4 adds
 * RPE/RIR, copy-previous and last-session display, Phase 5 the timer.
 *
 * Summary view (after "إنهاء الجلسة"): duration, total volume,
 * completed sets, and — for a FREE session — a quick-name dialog to
 * save it as a new routine (exercises in order, target_sets = executed
 * sets). For a routine session there is also an explicit "تحديث الجدول
 * الأصلي" button; nothing updates the routine automatically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    viewModel: SessionViewModel,
    onBack: () -> Unit,
    onOpenRoutine: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPicker by remember { mutableStateOf(false) }
    var showSaveRoutineDialog by remember { mutableStateOf(false) }
    var routineName by remember { mutableStateOf("") }
    val context = LocalContext.current

    // Phase 5 (point 2) — POST_NOTIFICATIONS is requested smoothly on
    // first timer use (Android 13+, target SDK 34). The timer still
    // counts down in-app if the user declines; only the background
    // notification is lost. The launcher is created once, outside the
    // start-rest call, so the permission result can start the timer.
    var pendingRestDuration by remember { mutableStateOf<Int?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pendingRestDuration?.let { duration ->
            pendingRestDuration = null
            if (granted) viewModel.startRest(duration)
            else viewModel.startRest(duration) // in-app timer still runs
        }
    }
    val requestRestWithPermission: (Int) -> Unit = { duration ->
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingRestDuration = duration
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startRest(duration)
        }
    }

    // Service broadcasts: +15/+30 pressed in the notification, or the
    // timer finishing while the screen is locked.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    RestTimerService.BROADCAST_REST_UPDATED ->
                        viewModel.onRestUpdated(intent.getLongExtra(RestTimerService.EXTRA_END_ELAPSED, 0L))
                    RestTimerService.BROADCAST_REST_FINISHED -> viewModel.onRestFinished()
                    RestTimerService.BROADCAST_REST_STOPPED -> viewModel.onRestStopped()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(RestTimerService.BROADCAST_REST_UPDATED)
            addAction(RestTimerService.BROADCAST_REST_FINISHED)
            addAction(RestTimerService.BROADCAST_REST_STOPPED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.savedRoutineId) {
        state.savedRoutineId?.let { onOpenRoutine(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(state.session?.title ?: "جلسة تدريب") },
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
        val session = state.session
        if (session == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text("الجلسة غير موجودة.")
                OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) { Text("رجوع") }
            }
            return@Scaffold
        }

        if (state.isFinished) {
            SessionSummaryView(
                state = state,
                onSaveAsRoutine = { showSaveRoutineDialog = true },
                onApplyToRoutine = viewModel::applyToRoutine,
                onBack = onBack,
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (session.source == SessionSource.FREE) "جلسة حرة — التعديل هنا لا يغيّر أي جدول."
                    else "جلسة من جدول — التعديل هنا لا يغيّر الجدول الأصلي إلا باختيارك الصريح في الملخص.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Phase 5 — rest timer bar: auto-starts when a set is
                // completed (if enabled in Settings), or start manually.
                if (state.isRestRunning) {
                    RestTimerBar(
                        remainingSeconds = state.restRemainingSeconds,
                        onSkip = viewModel::skipRest,
                        onAdd15 = { viewModel.addRestSeconds(RestTimer.ADD_15_SECONDS) },
                        onAdd30 = { viewModel.addRestSeconds(RestTimer.ADD_30_SECONDS) },
                    )
                } else {
                    OutlinedButton(
                        onClick = { requestRestWithPermission(RestTimer.DEFAULT_REST_SECONDS) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("بدء مؤقت الراحة") }
                }
                if (state.exercises.isEmpty()) {
                    Text("لا توجد تمارين في الجلسة بعد — أضف أول تمرين.")
                }
                state.exercises.forEach { summary ->
                    SessionExerciseCard(
                        summary = summary,
                        lastPerformance = state.lastPerformances[summary.sessionExercise.exerciseId],
                        onMoveUp = { viewModel.moveExercise(summary.sessionExercise, true) },
                        onMoveDown = { viewModel.moveExercise(summary.sessionExercise, false) },
                        onRemove = { viewModel.removeExercise(summary.sessionExercise) },
                        onAddSet = { viewModel.addSet(summary.sessionExercise.id) },
                        onCopyPreviousSet = { viewModel.copyPreviousSet(summary.sessionExercise) },
                        onCopyPreviousSession = { viewModel.copyPreviousSession(summary.sessionExercise) },
                        onDeleteSet = viewModel::deleteSet,
                        onToggleSet = viewModel::toggleSetCompleted,
                        onUpdateSet = viewModel::updateSet,
                    )
                }
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(" إضافة تمرين للجلسة")
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::finishSession,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Text(" إنهاء الجلسة", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (showPicker) {
            ExercisePickerDialog(
                exercises = state.activeExercises,
                title = "اختار تمرينًا",
                onPick = { exercise ->
                    viewModel.addExercise(exercise.id)
                    showPicker = false
                },
                onDismiss = { showPicker = false },
            )
        }

        // Phase 6 — live PR celebration dialog.
        state.prEvent?.let { prEvent ->
            AlertDialog(
                onDismissRequest = viewModel::consumePrEvent,
                title = { Text("رقم قياسي جديد! 🔥") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${prEvent.labelAr}: ${prEvent.valueKg.toInt()} كجم")
                        state.prPhrase?.let { phrase ->
                            Text(phrase, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = viewModel::consumePrEvent) { Text("استمر!") }
                },
            )
        }

        if (showSaveRoutineDialog) {
            AlertDialog(
                onDismissRequest = { showSaveRoutineDialog = false },
                title = { Text("حفظ الجلسة كجدول جديد") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "سيُنسخ ${state.exercises.size} تمرينًا بنفس الترتيب، وعدد المجموعات المنفذة سيصبح target_sets الافتراضي لكل تمرين.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            value = routineName,
                            onValueChange = { routineName = it },
                            label = { Text("اسم الجدول الجديد") },
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.saveAsRoutine(routineName)
                        showSaveRoutineDialog = false
                    }) { Text("حفظ كجدول") }
                },
                dismissButton = {
                    TextButton(onClick = { showSaveRoutineDialog = false }) { Text("إلغاء") }
                },
            )
        }
    }
}

/** Phase 5 — in-session rest countdown bar. */
@Composable
private fun RestTimerBar(
    remainingSeconds: Long,
    onSkip: () -> Unit,
    onAdd15: () -> Unit,
    onAdd30: () -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("راحة", style = MaterialTheme.typography.titleMedium)
            Text(
                RestTimer.format(remainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSkip) { Text("تخطي") }
                OutlinedButton(onClick = onAdd15) { Text("+15 ث") }
                OutlinedButton(onClick = onAdd30) { Text("+30 ث") }
            }
        }
    }
}

@Composable
private fun SessionSummaryView(
    state: com.shidda.app.ui.session.SessionUiState,
    onSaveAsRoutine: () -> Unit,
    onApplyToRoutine: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = state.session ?: return
    val completedSets = state.exercises.sumOf { summary -> summary.sets.count { it.isCompleted } }
    val totalSets = state.exercises.sumOf { it.sets.size }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ملخص الجلسة", style = MaterialTheme.typography.headlineMedium)
        Text("المدة: ${session.durationSeconds / 60} دقيقة", style = MaterialTheme.typography.bodyLarge)
        Text("الحجم التدريبي: ${session.totalVolume.toInt()} كجم", style = MaterialTheme.typography.bodyLarge)
        Text("المجموعات المكتملة: $completedSets من $totalSets", style = MaterialTheme.typography.bodyLarge)
        state.exercises.forEach { summary ->
            val done = summary.sets.count { it.isCompleted }
            Text(
                "${summary.sessionExercise.snapshotNameAr} — $done/${summary.sets.size} مجموعات",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (session.source == SessionSource.FREE) {
            Button(onClick = onSaveAsRoutine, modifier = Modifier.fillMaxWidth()) {
                Text("حفظ الجلسة كجدول جديد")
            }
        } else {
            OutlinedButton(onClick = onApplyToRoutine, modifier = Modifier.fillMaxWidth()) {
                Text("تحديث الجدول الأصلي من هذه الجلسة")
            }
            Text(
                "اختياري تمامًا — بدون هذه الضغطة، الجدول الأصلي يبقى كما هو.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("رجوع") }
    }
}

@Composable
private fun SessionExerciseCard(
    summary: SessionExerciseSummary,
    lastPerformance: com.shidda.app.data.repository.LastPerformance?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onAddSet: () -> Unit,
    onCopyPreviousSet: () -> Unit,
    onCopyPreviousSession: () -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleSet: (GymSet) -> Unit,
    onUpdateSet: (GymSet) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(summary.sessionExercise.snapshotNameAr, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Row {
                IconButton(onClick = onMoveUp) { Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى") }
                IconButton(onClick = onMoveDown) { Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل") }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "حذف من الجلسة") }
            }
        }
        // Phase 4 — last session's numbers beside the input fields.
        if (lastPerformance != null) {
            Text(
                "آخر مرة: ${lastPerformance.summaryText()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        summary.sets.forEach { set ->
            SetRow(set = set, onToggle = { onToggleSet(set) }, onDelete = { onDeleteSet(set.id) }, onUpdate = onUpdateSet)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAddSet) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" إضافة مجموعة")
            }
            OutlinedButton(onClick = onCopyPreviousSet) { Text("نسخ السابقة") }
            OutlinedButton(onClick = onCopyPreviousSession) { Text("نسخ الجلسة السابقة") }
        }
    }
}

@Composable
private fun SetRow(
    set: GymSet,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: (GymSet) -> Unit,
) {
    // Local text state per row. Values are committed on Done AND when
    // the field loses focus (Phase 4, point 1), so tapping the ✓
    // checkbox straight after typing never loses the value.
    var weightText by remember(set.id) { mutableStateOf(if (set.weightKg == 0.0) "" else formatWeight(set.weightKg)) }
    var repsText by remember(set.id) { mutableStateOf(if (set.reps == 0) "" else set.reps.toString()) }
    var rpeText by remember(set.id) { mutableStateOf(set.rpe?.toString() ?: "") }
    var rirText by remember(set.id) { mutableStateOf(set.rir?.toString() ?: "") }
    // Last committed values, to avoid duplicate updates on focus loss.
    var committed by remember(set.id) {
        mutableStateOf(
            Triple(weightText, repsText, rpeText to rirText),
        )
    }
    val commit: () -> Unit = {
        val current = Triple(weightText, repsText, rpeText to rirText)
        if (current != committed) {
            committed = current
            onUpdate(
                set.copy(
                    weightKg = weightText.toDoubleOrNull() ?: 0.0,
                    reps = repsText.toIntOrNull() ?: 0,
                    rpe = rpeText.toIntOrNull()?.takeIf { com.shidda.app.domain.RpeRir.isValidRpe(it) },
                    rir = rirText.toIntOrNull()?.takeIf { com.shidda.app.domain.RpeRir.isValidRir(it) },
                ),
            )
        }
    }
    val focusSaver = Modifier.onFocusChanged { focusState ->
        if (!focusState.isFocused) commit()
    }
    val hint = com.shidda.app.domain.RpeRir.hintText(
        rpeText.toIntOrNull(), rirText.toIntOrNull(),
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("م${set.setNumber}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp))
            // Phase 4 (point 2) — one-hand quick weight buttons.
            OutlinedButton(
                onClick = {
                    val current = weightText.toDoubleOrNull() ?: 0.0
                    val next = (current - com.shidda.app.domain.RpeRir.WEIGHT_STEP_KG).coerceAtLeast(0.0)
                    weightText = formatWeight(next)
                    onUpdate(set.copy(weightKg = next, reps = repsText.toIntOrNull() ?: set.reps))
                    committed = Triple(weightText, repsText, rpeText to rirText)
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text("−2.5", style = MaterialTheme.typography.bodyMedium) }
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                modifier = Modifier.weight(1f).then(focusSaver),
                label = { Text("وزن كجم") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
            )
            OutlinedButton(
                onClick = {
                    val current = weightText.toDoubleOrNull() ?: 0.0
                    val next = current + com.shidda.app.domain.RpeRir.WEIGHT_STEP_KG
                    weightText = formatWeight(next)
                    onUpdate(set.copy(weightKg = next, reps = repsText.toIntOrNull() ?: set.reps))
                    committed = Triple(weightText, repsText, rpeText to rirText)
                },
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text("+2.5", style = MaterialTheme.typography.bodyMedium) }
            OutlinedTextField(
                value = repsText,
                onValueChange = { repsText = it.filter { c -> c.isDigit() }.take(3) },
                modifier = Modifier.weight(0.7f).then(focusSaver),
                label = { Text("عدات") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
            )
            Checkbox(checked = set.isCompleted, onCheckedChange = {
                commit()
                onToggle()
            })
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف المجموعة")
            }
        }
        // Phase 4 — optional RPE / RIR with the visual equivalence hint.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = rpeText,
                onValueChange = { rpeText = it.filter { c -> c.isDigit() }.take(2) },
                modifier = Modifier.width(72.dp).then(focusSaver),
                label = { Text("RPE") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
            )
            OutlinedTextField(
                value = rirText,
                onValueChange = { rirText = it.filter { c -> c.isDigit() }.take(2) },
                modifier = Modifier.width(72.dp).then(focusSaver),
                label = { Text("RIR") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
            )
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatWeight(weight: Double): String =
    if (weight % 1.0 == 0.0) weight.toInt().toString() else weight.toString()
