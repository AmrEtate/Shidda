package com.shidda.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shidda.app.data.db.ExerciseStatus
import com.shidda.app.data.repository.ExerciseDetail
import com.shidda.app.data.repository.ShiddaRepository
import java.io.File
import kotlinx.coroutines.launch

/**
 * Phase 2 — Exercise detail (read view).
 * Shows the photo, notes, primary / secondary muscles and equipment,
 * with Edit / Archive / Restore actions. History is never edited here:
 * renaming the exercise does not rewrite past sessions (snapshot rule).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    repository: ShiddaRepository,
    exerciseId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onArchivedOrRestored: () -> Unit,
) {
    var detail by remember { mutableStateOf<ExerciseDetail?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(exerciseId) {
        detail = repository.getExerciseDetail(exerciseId)
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.exercise?.nameAr ?: "تفاصيل التمرين") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        },
    ) { padding ->
        if (isLoading) {
            Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
            }
            return@Scaffold
        }
        val item = detail
        if (item == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text("التمرين غير موجود.")
                OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) { Text("رجوع للمكتبة") }
            }
            return@Scaffold
        }
        val archived = item.exercise.status == ExerciseStatus.ARCHIVED
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (archived) AssistChip(onClick = {}, label = { Text("مؤرشف — مخفي من الاختيار، وسجله محفوظ") })
            item.exercise.imagePath?.let { path ->
                AsyncImage(
                    model = File(path),
                    contentDescription = "صورة التمرين",
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentScale = ContentScale.Crop,
                )
            }
            if (item.exercise.notes.isNotBlank()) {
                Text("ملاحظات", style = MaterialTheme.typography.titleMedium)
                Text(item.exercise.notes, style = MaterialTheme.typography.bodyLarge)
            }
            Text("العضلات الأساسية", style = MaterialTheme.typography.titleMedium)
            Text(
                if (item.primaryMuscles.isEmpty()) "—" else item.primaryMuscles.joinToString("، ") { it.nameAr },
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("العضلات الثانوية", style = MaterialTheme.typography.titleMedium)
            Text(
                if (item.secondaryMuscles.isEmpty()) "—" else item.secondaryMuscles.joinToString("، ") { it.nameAr },
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("المعدات", style = MaterialTheme.typography.titleMedium)
            Text(
                if (item.equipment.isEmpty()) "—" else item.equipment.joinToString("، ") { it.nameAr },
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onEdit(item.exercise.id) }, modifier = Modifier.weight(1f)) {
                    Text("تعديل")
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            if (archived) repository.restoreExercise(item.exercise.id)
                            else repository.archiveExercise(item.exercise.id)
                            onArchivedOrRestored()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        if (archived) Icons.Filled.Restore else Icons.Filled.Archive,
                        contentDescription = null,
                    )
                    Text(if (archived) " استرجاع" else " أرشفة")
                }
            }
        }
    }
}
