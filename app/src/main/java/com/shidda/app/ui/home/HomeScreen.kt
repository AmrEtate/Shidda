package com.shidda.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Phase 9 — the Home tab: resume, start training, last workout. */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onResumeSession: (Long) -> Unit,
    onOpenRoutines: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val dateFormat = SimpleDateFormat("EEEE d MMMM yyyy", Locale("ar"))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("شدّة", style = MaterialTheme.typography.headlineLarge)
        Text(
            "جاهز للتمرين؟ ابدأ جلسة حرة أو اختر يومًا من جداولك.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            return@Column
        }

        state.activeSession?.let { active ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("لديك جلسة نشطة غير مكتملة", style = MaterialTheme.typography.titleMedium)
                    Text(active.title, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = { onResumeSession(active.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text("استئناف الجلسة")
                    }
                }
            }
        }

        Button(
            onClick = {
                scope.launch {
                    val sessionId = viewModel.startFreeSession()
                    onResumeSession(sessionId)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("ابدأ تمرين حر") }
        OutlinedButton(
            onClick = onOpenRoutines,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("ابدأ من جداولي") }

        state.lastSession?.let { last ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("آخر جلسة", style = MaterialTheme.typography.titleMedium)
                    Text(last.title, style = MaterialTheme.typography.bodyLarge)
                    Text(dateFormat.format(Date(last.startedAt)), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${state.lastSessionExerciseCount} تمرين • الحجم الكلي ${"%.0f".format(last.totalVolume)} كجم",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } ?: run {
            Spacer(Modifier.height(4.dp))
            Text(
                "لسه مفيش جلسات مكتملة — أول تمرين ليك هيظهر هنا.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
