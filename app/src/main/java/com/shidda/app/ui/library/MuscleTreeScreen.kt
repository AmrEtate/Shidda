package com.shidda.app.ui.library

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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.shidda.app.data.db.MuscleGroup
import com.shidda.app.data.db.MuscleRegion
import com.shidda.app.data.db.MuscleSubgroup

private sealed interface EditTarget {
    data class Region(val item: MuscleRegion) : EditTarget
    data class Group(val item: MuscleGroup) : EditTarget
    data class Subgroup(val item: MuscleSubgroup) : EditTarget
    data class NewRegion(val dummy: Unit = Unit) : EditTarget
    data class NewGroup(val regionId: Long) : EditTarget
    data class NewSubgroup(val groupId: Long) : EditTarget
}

/**
 * Phase 2 — Muscle tree management (3 levels).
 * Add / rename at any level. Delete is always a safe deactivation:
 * the node turns grey, disappears from pickers, linked exercises keep
 * their rows, and it can be restored from here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuscleTreeScreen(
    viewModel: MuscleTreeViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var editTarget by remember { mutableStateOf<EditTarget?>(null) }
    var editName by remember { mutableStateOf("") }
    var editSynonyms by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    fun openEdit(target: EditTarget, name: String, synonyms: String = "") {
        editTarget = target
        editName = name
        editSynonyms = synonyms
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("إدارة العضلات") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { openEdit(EditTarget.NewRegion(), "") }) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة منطقة")
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading || state.tree == null) {
            Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
            }
            return@Scaffold
        }
        val tree = state.tree!!
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    "الحذف هنا إخفاء آمن فقط — التمارين المرتبطة بأي عنصر مخفي تفضل سليمة، ويمكن استرجاعه من هنا.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(tree.regions, key = { it.id }) { region ->
                TreeRow(
                    title = region.nameAr,
                    active = region.isActive,
                    custom = region.isCustom,
                    level = 0,
                    onEdit = { openEdit(EditTarget.Region(region), region.nameAr) },
                    onDelete = { viewModel.deactivateRegion(region.id, region.nameAr) },
                    onRestore = { viewModel.reactivateRegion(region.id) },
                    onAddChild = { openEdit(EditTarget.NewGroup(region.id), "") },
                    addChildLabel = "إضافة مجموعة",
                )
                tree.groupsFor(region.id).forEach { group ->
                    TreeRow(
                        title = group.nameAr,
                        active = group.isActive,
                        custom = group.isCustom,
                        level = 1,
                        onEdit = { openEdit(EditTarget.Group(group), group.nameAr) },
                        onDelete = { viewModel.deactivateGroup(group.id, group.nameAr) },
                        onRestore = { viewModel.reactivateGroup(group.id) },
                        onAddChild = { openEdit(EditTarget.NewSubgroup(group.id), "") },
                        addChildLabel = "إضافة جزء",
                    )
                    tree.subgroupsFor(group.id).forEach { subgroup ->
                        TreeRow(
                            title = subgroup.nameAr,
                            active = subgroup.isActive,
                            custom = subgroup.isCustom,
                            level = 2,
                            onEdit = {
                                openEdit(
                                    EditTarget.Subgroup(subgroup),
                                    subgroup.nameAr,
                                    subgroup.synonymsAr ?: "",
                                )
                            },
                            onDelete = { viewModel.deactivateSubgroup(subgroup.id, subgroup.nameAr) },
                            onRestore = { viewModel.reactivateSubgroup(subgroup.id) },
                            onAddChild = null,
                            addChildLabel = "",
                        )
                    }
                }
            }
        }

        editTarget?.let { target ->
            val isNew = target is EditTarget.NewRegion || target is EditTarget.NewGroup || target is EditTarget.NewSubgroup
            val isSubgroup = target is EditTarget.Subgroup || target is EditTarget.NewSubgroup
            AlertDialog(
                onDismissRequest = { editTarget = null },
                title = { Text(if (isNew) "إضافة جديدة" else "تعديل الاسم") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("الاسم بالعربية") },
                            singleLine = true,
                        )
                        if (isSubgroup) {
                            OutlinedTextField(
                                value = editSynonyms,
                                onValueChange = { editSynonyms = it },
                                label = { Text("مرادفات (اختياري، مفصولة بفاصلة)") },
                                singleLine = true,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        when (target) {
                            is EditTarget.NewRegion -> viewModel.addRegion(editName)
                            is EditTarget.NewGroup -> viewModel.addGroup(target.regionId, editName)
                            is EditTarget.NewSubgroup -> viewModel.addSubgroup(target.groupId, editName, editSynonyms.ifBlank { null })
                            is EditTarget.Region -> viewModel.renameRegion(target.item, editName)
                            is EditTarget.Group -> viewModel.renameGroup(target.item, editName)
                            is EditTarget.Subgroup -> viewModel.renameSubgroup(target.item, editName, editSynonyms.ifBlank { null })
                        }
                        editTarget = null
                    }) { Text("حفظ") }
                },
                dismissButton = {
                    TextButton(onClick = { editTarget = null }) { Text("إلغاء") }
                },
            )
        }
    }
}

@Composable
private fun TreeRow(
    title: String,
    active: Boolean,
    custom: Boolean,
    level: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onAddChild: (() -> Unit)?,
    addChildLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = (level * 20).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title + (if (!active) " (مخفي)" else "") + (if (custom) " • مخصص" else ""),
            style = when (level) {
                0 -> MaterialTheme.typography.titleLarge
                1 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.bodyLarge
            },
            color = if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Row {
            if (onAddChild != null) {
                IconButton(onClick = onAddChild) {
                    Icon(Icons.Filled.Add, contentDescription = addChildLabel)
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "تعديل")
            }
            if (active) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "إخفاء")
                }
            } else {
                IconButton(onClick = onRestore) {
                    Icon(Icons.Filled.Restore, contentDescription = "استرجاع")
                }
            }
        }
    }
}
