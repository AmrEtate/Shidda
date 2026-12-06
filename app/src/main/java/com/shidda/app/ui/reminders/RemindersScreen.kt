package com.shidda.app.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.shidda.app.data.db.PhraseCategory
import com.shidda.app.data.db.ReminderPhrase

/**
 * Phase 7 — phrase management.
 * Builtin phrases (the 49 seeds) can be enabled/disabled but never
 * deleted; the user's own phrases can be added, edited and deleted.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var newText by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(PhraseCategory.MOTIVATIONAL) }
    var editing by remember { mutableStateOf<ReminderPhrase?>(null) }
    var editText by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("العبارات والأذكار") },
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
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("أضف عبارتك الخاصة", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = newText,
                onValueChange = { newText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("نص العبارة…") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = newCategory == PhraseCategory.ISLAMIC,
                    onClick = { newCategory = PhraseCategory.ISLAMIC },
                    label = { Text("إسلامية") },
                )
                FilterChip(
                    selected = newCategory == PhraseCategory.MOTIVATIONAL,
                    onClick = { newCategory = PhraseCategory.MOTIVATIONAL },
                    label = { Text("تحفيزية") },
                )
                FilterChip(
                    selected = newCategory == PhraseCategory.COMEBACK,
                    onClick = { newCategory = PhraseCategory.COMEBACK },
                    label = { Text("عودة بعد انقطاع") },
                )
            }
            Button(onClick = {
                viewModel.addPhrase(newText, newCategory)
                newText = ""
            }) { Text("إضافة العبارة") }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.phrases, key = { it.id }) { phrase ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(phrase.textAr, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                categoryLabel(phrase.category) +
                                    (if (phrase.isBuiltin) " • مدمجة" else " • خاصة بك"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = phrase.isEnabled,
                            onCheckedChange = { viewModel.toggleEnabled(phrase) },
                        )
                        IconButton(onClick = {
                            editing = phrase
                            editText = phrase.textAr
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                        }
                        if (!phrase.isBuiltin) {
                            IconButton(onClick = { viewModel.deletePhrase(phrase) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف")
                            }
                        }
                    }
                }
            }
        }

        editing?.let { phrase ->
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text("تعديل العبارة") },
                text = {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("نص العبارة") },
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.updatePhraseText(phrase, editText)
                        editing = null
                    }) { Text("حفظ") }
                },
                dismissButton = {
                    TextButton(onClick = { editing = null }) { Text("إلغاء") }
                },
            )
        }
    }
}

private fun categoryLabel(category: PhraseCategory): String = when (category) {
    PhraseCategory.ISLAMIC -> "إسلامية"
    PhraseCategory.MOTIVATIONAL -> "تحفيزية"
    PhraseCategory.PR -> "رقم قياسي"
    PhraseCategory.SESSION_END -> "نهاية جلسة"
    PhraseCategory.COMEBACK -> "عودة بعد انقطاع"
    PhraseCategory.QUOTE -> "اقتباس"
}
