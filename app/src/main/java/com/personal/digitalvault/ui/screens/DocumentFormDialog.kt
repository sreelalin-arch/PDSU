package com.personal.digitalvault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.db.FolderEntity
import com.personal.digitalvault.ui.components.Pill
import com.personal.digitalvault.util.formatDay

private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentFormDialog(
    title: String,
    confirmLabel: String,
    subtitle: String?,
    initialName: String,
    initialFolderId: Long,
    initialOwnerId: Long,
    initialIssueDay: Long? = null,
    initialExpiryDay: Long?,
    folders: List<FolderEntity>,
    prefs: VaultPrefs,
    notice: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, folderId: Long, ownerId: Long, issueDay: Long?, expiryDay: Long?) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initialName) }
    var folderId by remember { mutableStateOf(initialFolderId) }
    var ownerId by remember { mutableStateOf(initialOwnerId) }
    var issue by remember { mutableStateOf(initialIssueDay) }
    var expiry by remember { mutableStateOf(initialExpiryDay) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (subtitle != null) {
                    Text(subtitle, color = colors.onSurfaceVariant, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                }
                if (notice != null) {
                    Text(
                        text = notice,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant)
                            .padding(12.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Document name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FieldLabel("Category")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folders.forEach { f ->
                        Pill(f.name, f.id == folderId) { folderId = f.id }
                    }
                }
                FieldLabel("Belongs to")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill("${prefs.name} (me)", ownerId == 0L) { ownerId = 0L }
                    prefs.family.forEach { m ->
                        Pill(m.name, ownerId == m.id) { ownerId = m.id }
                    }
                }
                DateField("Issue date (optional)", issue) { issue = it }
                DateField("Expiry date (optional)", expiry) { expiry = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), folderId, ownerId, issue, expiry) }
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: Long?, onChange: (Long?) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    FieldLabel(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = value?.let { formatDay(it) } ?: "Not set",
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = { showPicker = true }) { Text("Set date") }
        if (value != null) {
            TextButton(onClick = { onChange(null) }) { Text("Clear") }
        }
    }
    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value?.let { it * MILLIS_PER_DAY }
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(it / MILLIS_PER_DAY) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}
