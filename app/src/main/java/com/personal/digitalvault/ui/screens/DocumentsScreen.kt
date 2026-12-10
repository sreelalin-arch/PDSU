package com.personal.digitalvault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.ui.components.DocRow
import com.personal.digitalvault.util.daysLeft
import com.personal.digitalvault.util.ownerName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    prefs: VaultPrefs,
    repo: VaultRepository,
    ownerFilter: Long?,
    onClearOwner: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val docs by repo.documents.collectAsState(initial = emptyList())
    val folders by repo.folders.collectAsState(initial = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var expiringOnly by rememberSaveable { mutableStateOf(false) }
    var sortByName by rememberSaveable { mutableStateOf(false) }

    val folderNames = folders.associate { it.id to it.name }
    val filtered = docs.filter { d ->
        (folderId == null || d.folderId == folderId) &&
            (ownerFilter == null || d.ownerId == ownerFilter) &&
            (!expiringOnly || (daysLeft(d.expiryDay)?.let { it <= 90 } == true)) &&
            (query.isBlank() ||
                d.name.contains(query, ignoreCase = true) ||
                ownerName(prefs, d.ownerId).contains(query, ignoreCase = true) ||
                (folderNames[d.folderId] ?: "").contains(query, ignoreCase = true) ||
                (d.extractedText?.contains(query, ignoreCase = true) == true))
    }.let { list -> if (sortByName) list.sortedBy { it.name.lowercase() } else list }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text("Documents", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search name, person or category") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ownerFilter != null) {
                item {
                    FilterChip(
                        selected = true,
                        onClick = onClearOwner,
                        label = { Text("${ownerName(prefs, ownerFilter)}  ✕") }
                    )
                }
            }
            item {
                FilterChip(
                    selected = folderId == null && !expiringOnly,
                    onClick = { folderId = null; expiringOnly = false },
                    label = { Text("All") }
                )
            }
            item {
                FilterChip(
                    selected = expiringOnly,
                    onClick = { expiringOnly = !expiringOnly },
                    label = { Text("Expiring") }
                )
            }
            items(folders, key = { it.id }) { f ->
                FilterChip(
                    selected = folderId == f.id,
                    onClick = { folderId = if (folderId == f.id) null else f.id },
                    label = { Text(f.name) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sort:", color = colors.onSurfaceVariant, fontSize = 13.sp)
            TextButton(onClick = { sortByName = false }) {
                Text("Newest", color = if (!sortByName) colors.primary else colors.onSurfaceVariant)
            }
            TextButton(onClick = { sortByName = true }) {
                Text("A–Z", color = if (sortByName) colors.primary else colors.onSurfaceVariant)
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (docs.isEmpty()) "No documents yet" else "No documents match",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (docs.isEmpty()) {
                        Text(
                            "Add your passport, licence, insurance and more.",
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )
                        Button(onClick = onAdd) { Text("Add your first document") }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { d ->
                    DocRow(
                        doc = d,
                        subtitle = "${folderNames[d.folderId] ?: "Other"} · ${ownerName(prefs, d.ownerId)}",
                        onClick = { onOpen(d.id) }
                    )
                }
            }
        }
    }
}
