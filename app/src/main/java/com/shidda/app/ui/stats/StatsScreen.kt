package com.shidda.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shidda.app.domain.ProgressCalculations

/**
 * Phase 6 — stats tab.
 *
 * Top: weekly muscle summary (completed sets only, rule 2) — sets and
 * volume per primary muscle subgroup since Monday.
 * Below: pick an exercise, see its PR cards (max weight, estimated
 * 1RM, max session volume) and its progress charts (weight / volume
 * toggle). A single-session exercise shows its one point clearly
 * (rule 3) instead of an empty chart.
 */
@Composable
fun StatsScreen(viewModel: StatsViewModel) {
    val state by viewModel.state.collectAsState()
    var showVolume by remember { mutableStateOf(false) }

    if (state.isLoading) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("الإحصائيات", style = MaterialTheme.typography.headlineMedium)

        Text("ملخص هذا الأسبوع (المجموعات المكتملة فقط)", style = MaterialTheme.typography.titleLarge)
        if (state.weeklySummary.isEmpty()) {
            Text("لا توجد مجموعات مكتملة هذا الأسبوع بعد.")
        } else {
            state.weeklySummary.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(row.subgroupNameAr, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${row.setCount} مجموعة — ${row.volumeKg.toInt()} كجم",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }

        Text("تطور تمرين", style = MaterialTheme.typography.titleLarge)
        if (state.activeExercises.isEmpty()) {
            Text("أضف تمارين من المكتبة أولًا.")
            return
        }
        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.activeExercises.size) { index ->
                val exercise = state.activeExercises[index]
                FilterChip(
                    selected = state.selectedExerciseId == exercise.id,
                    onClick = { viewModel.selectExercise(exercise.id) },
                    label = { Text(exercise.nameAr) },
                )
            }
        }

        val stats = state.exerciseStats
        if (stats == null) {
            Text("اختار تمرينًا لعرض إحصائياته.")
            return
        }
        // PR cards.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrCard(
                title = "أثقل وزن",
                value = stats.prs.maxWeightKg?.let { "${ProgressCalculations.formatWeight(it)} كجم" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            PrCard(
                title = "1RM تقديري",
                value = stats.prs.est1RmKg?.let { "${ProgressCalculations.formatWeight(it)} كجم" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            PrCard(
                title = "أعلى حجم جلسة",
                value = stats.prs.maxSessionVolumeKg?.let { "${it.toInt()} كجم" } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            "إجمالي المجموعات المكتملة: ${stats.prs.totalCompletedSets} — الحجم الكلي: ${stats.prs.totalVolumeKg.toInt()} كجم",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showVolume,
                onClick = { showVolume = false },
                label = { Text("الوزن الأقصى") },
            )
            FilterChip(
                selected = showVolume,
                onClick = { showVolume = true },
                label = { Text("حجم الجلسة") },
            )
        }
        ProgressChart(
            points = stats.progressPoints,
            valueSelector = if (showVolume) { { it.totalVolumeKg } } else { { it.maxWeightKg } },
            valueLabel = if (showVolume) "حجم الجلسة" else "أثقل وزن في الجلسة",
            unit = "كجم",
        )
    }
}

@Composable
private fun PrCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
