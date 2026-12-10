package com.personal.digitalvault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.FamilyMember
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.ui.components.PhotoAvatar
import com.personal.digitalvault.ui.components.rememberPhotoPicker
import kotlinx.coroutines.launch
import java.io.File

private val relations = listOf(
    "Spouse", "Father", "Mother", "Son", "Daughter", "Brother", "Sister", "Other"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilySection(prefs: VaultPrefs, repo: VaultRepository) {
    val colors = MaterialTheme.colorScheme
    var showDialog by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var nameField by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("Spouse") }
    var photo by remember { mutableStateOf<String?>(null) }
    var originalPhoto by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<FamilyMember?>(null) }
    var blocked by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val pickPhoto = rememberPhotoPicker { path ->
        photo?.let { if (it != originalPhoto) File(it).delete() }
        photo = path
    }

    val cancelDialog: () -> Unit = {
        photo?.let { if (it != originalPhoto) File(it).delete() }
        showDialog = false
    }

    Text(
        text = "Family members",
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 28.dp, bottom = 6.dp)
    )
    Text(
        "Add family members so you can file documents under the right person.",
        color = colors.onSurfaceVariant,
        fontSize = 13.sp
    )
    Spacer(Modifier.height(12.dp))

    prefs.family.forEach { m ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surfaceVariant)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhotoAvatar(m.photo, m.name, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(m.name, fontWeight = FontWeight.Medium)
                Text(m.relation, color = colors.onSurfaceVariant, fontSize = 13.sp)
            }
            TextButton(onClick = {
                editId = m.id
                nameField = m.name
                relation = m.relation
                photo = m.photo
                originalPhoto = m.photo
                showDialog = true
            }) { Text("Edit") }
            TextButton(onClick = {
                scope.launch {
                    val n = repo.countByOwner(m.id)
                    if (n > 0) {
                        blocked = "${m.name} has $n document(s). Delete them or change their owner first."
                    } else {
                        removing = m
                    }
                }
            }) { Text("Remove") }
        }
        Spacer(Modifier.height(8.dp))
    }

    Button(onClick = {
        editId = null
        nameField = ""
        relation = "Spouse"
        photo = null
        originalPhoto = null
        showDialog = true
    }) { Text("Add family member") }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = cancelDialog,
            title = { Text(if (editId == null) "Add family member" else "Edit family member") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PhotoAvatar(photo, nameField.ifBlank { "?" }, 64.dp)
                        Spacer(Modifier.width(14.dp))
                        OutlinedButton(onClick = pickPhoto) {
                            Text(if (photo == null) "Add photo" else "Change photo")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = nameField,
                        onValueChange = { nameField = it },
                        label = { Text("Full name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Relationship", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        relations.forEach { r ->
                            val selected = r == relation
                            Text(
                                text = r,
                                color = if (selected) colors.onPrimary else colors.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) colors.primary else colors.background)
                                    .clickable { relation = r }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nameField.isNotBlank(),
                    onClick = {
                        val id = editId
                        if (id == null) prefs.addFamily(nameField, relation, photo)
                        else prefs.updateFamily(id, nameField, relation, photo)
                        showDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = cancelDialog) { Text("Cancel") } }
        )
    }

    blocked?.let { msg ->
        AlertDialog(
            onDismissRequest = { blocked = null },
            title = { Text("Can’t remove yet") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { blocked = null }) { Text("OK") } }
        )
    }

    removing?.let { m ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${m.name}?") },
            text = { Text("This removes the person from your family list.") },
            confirmButton = {
                TextButton(onClick = {
                    prefs.removeFamily(m.id)
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } }
        )
    }
}
