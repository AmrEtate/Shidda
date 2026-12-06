package com.shidda.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp

/**
 * Phase 8 — backup / restore via the Storage Access Framework.
 * Export: the user picks where the ZIP is saved (device, Drive, …).
 * Restore: the user picks a ZIP; a warning dialog confirms that the
 * current data will be REPLACED. After a successful restore the app
 * must restart — the button does that cleanly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    viewModel: BackupViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRestoreWarning by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let { viewModel.exportBackup(it) } }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            pendingRestoreUri = it
            showRestoreWarning = true
        }
    }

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
                title = { Text("النسخ الاحتياطي") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "نسخة واحدة ZIP فيها كل شيء: قاعدة البيانات + صور التمارين + ملف metadata.json بإصدار القاعدة.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = { exportLauncher.launch(viewModel.defaultFileName()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isBusy,
            ) { Text("إنشاء نسخة احتياطية") }
            OutlinedButton(
                onClick = { restoreLauncher.launch(arrayOf("application/zip")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isBusy,
            ) { Text("استعادة نسخة احتياطية") }
            Text(
                "قبل الاستعادة: النظام بيفحص الملف أولًا (metadata + إصدار القاعدة + سلامة SQLite)، وبيحتفظ بنسخة من بياناتك الحالية؛ لو فشلت الاستعادة لأي سبب بترجع بياناتك القديمة سليمة. بعد استعادة ناجحة لازم إعادة تشغيل التطبيق.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.isBusy) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp))
            }
            if (state.needsRestart) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::restartApp,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("إعادة تشغيل التطبيق الآن") }
            }
        }

        if (showRestoreWarning) {
            AlertDialog(
                onDismissRequest = { showRestoreWarning = false },
                title = { Text("استعادة نسخة احتياطية؟") },
                text = {
                    Text(
                        "سيتم استبدال كل البيانات الحالية (التمارين والجداول والجلسات والإحصائيات والصور) بمحتوى النسخة. " +
                            "الملف سيُفحص أولًا، ونسخة من بياناتك الحالية محفوظة للتراجع لو فشلت الاستعادة.",
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        showRestoreWarning = false
                        pendingRestoreUri?.let { viewModel.restoreBackup(it) }
                        pendingRestoreUri = null
                    }) { Text("استعادة") }
                },
                dismissButton = {
                    TextButton(onClick = { showRestoreWarning = false }) { Text("إلغاء") }
                },
            )
        }
    }
}
