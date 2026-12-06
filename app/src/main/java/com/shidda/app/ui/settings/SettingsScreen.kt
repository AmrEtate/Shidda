package com.shidda.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shidda.app.domain.ReminderScheduling
import com.shidda.app.domain.RestTimer

/**
 * Phase 5 — settings: rest-timer defaults + theme.
 * Default rest duration (15–600 s) is used when a set is completed
 * and no per-exercise override exists; auto-start can be switched off
 * so the timer only starts from the manual button in the session.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onManagePhrases: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var restText by remember(state.defaultRestSeconds) {
        mutableStateOf(state.defaultRestSeconds.toString())
    }
    var reminderHourText by remember(state.reminderHour) {
        mutableStateOf(state.reminderHour.toString())
    }
    var reminderMinuteText by remember(state.reminderMinute) {
        mutableStateOf(state.reminderMinute.toString().padStart(2, '0'))
    }
    var missedDaysText by remember(state.missedDaysThreshold) {
        mutableStateOf(state.missedDaysThreshold.toString())
    }

    if (state.isLoading) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineMedium)

        Text("مؤقت الراحة", style = MaterialTheme.typography.titleLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("التشغيل التلقائي عند إتمام مجموعة", modifier = Modifier.weight(1f))
            Switch(
                checked = state.autoStartTimer,
                onCheckedChange = viewModel::setAutoStartTimer,
            )
        }
        Text(
            "لو مفعّل، المؤقت بيبدأ لوحده أول ما تعلّم مجموعة ✓، بالمدة الافتراضية أو مدة التمرين الخاصة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = restText,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() }.take(3)
                restText = filtered
                filtered.toIntOrNull()?.let { viewModel.setDefaultRestSeconds(it) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("مدة الراحة الافتراضية (ثانية، ${RestTimer.MIN_REST_SECONDS}–${RestTimer.MAX_REST_SECONDS})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )

        Text("المظهر", style = MaterialTheme.typography.titleLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("الوضع الليلي (الافتراضي)", modifier = Modifier.weight(1f))
            Switch(
                checked = state.darkMode,
                onCheckedChange = viewModel::setDarkMode,
            )
        }
        Text(
            "اللون البرتقالي الناري #FF4500 ثابت كهوية في الوضعين.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("بداية الأسبوع", style = MaterialTheme.typography.titleLarge)
        Text(
            "بتحدد بداية الأسبوع في ملخص الإحصائيات الأسبوعي.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderScheduling.WeekStart.entries.forEach { option ->
                FilterChip(
                    selected = state.weekStart == option,
                    onClick = { viewModel.setWeekStart(option) },
                    label = { Text(option.labelAr) },
                )
            }
        }

        Text("التنبيهات", style = MaterialTheme.typography.titleLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("تفعيل التنبيهات اليومية وتذكير الانقطاع", modifier = Modifier.weight(1f))
            Switch(
                checked = state.remindersEnabled,
                onCheckedChange = viewModel::setRemindersEnabled,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = reminderHourText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(2)
                    reminderHourText = filtered
                    val hour = filtered.toIntOrNull() ?: return@OutlinedTextField
                    if (hour in 0..23) viewModel.setReminderTime(hour, state.reminderMinute)
                },
                modifier = Modifier.weight(1f),
                label = { Text("ساعة التذكير (0–23)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = reminderMinuteText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(2)
                    reminderMinuteText = filtered
                    val minute = filtered.toIntOrNull() ?: return@OutlinedTextField
                    if (minute in 0..59) viewModel.setReminderTime(state.reminderHour, minute)
                },
                modifier = Modifier.weight(1f),
                label = { Text("الدقيقة (0–59)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Text("فئة التذكير اليومي", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderScheduling.ReminderCategories.entries.forEach { option ->
                FilterChip(
                    selected = state.reminderCategories == option,
                    onClick = { viewModel.setReminderCategories(option) },
                    label = { Text(option.labelAr) },
                )
            }
        }
        OutlinedTextField(
            value = missedDaysText,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() }.take(2)
                missedDaysText = filtered
                filtered.toIntOrNull()?.let { viewModel.setMissedDaysThreshold(it) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("تذكير الانقطاع بعد كم يوم بدون تمرين؟ (1–14)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text(
            "تذكير الانقطاع بيتبعت الساعة 10 صباحًا بس، ولو الجهاز كان مقفول وقتها واتأخر الإرسال لليل، مش بيتبعت برّه 9 صباحًا–9 مساءً.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onManagePhrases, modifier = Modifier.fillMaxWidth()) {
            Text("إدارة العبارات والأذكار")
        }

        Text("النسخ الاحتياطي", style = MaterialTheme.typography.titleLarge)
        Button(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) {
            Text("النسخ الاحتياطي والاستعادة")
        }
        Text(
            "نسخة ZIP كاملة (قاعدة البيانات + الصور + metadata.json) — تصدير واستعادة عبر اختيار الملف.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
