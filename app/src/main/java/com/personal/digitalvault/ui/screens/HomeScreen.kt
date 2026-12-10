package com.personal.digitalvault.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.ui.components.DocRow
import com.personal.digitalvault.ui.components.PhotoFill
import com.personal.digitalvault.util.daysLeft
import com.personal.digitalvault.util.greeting
import com.personal.digitalvault.util.ownerName

private class Person(val id: Long, val name: String, val relation: String, val photo: String?)

private class QuickAction(val label: String, val onClick: () -> Unit)

@Composable
fun HomeScreen(
    prefs: VaultPrefs,
    repo: VaultRepository,
    onViewDocuments: (Long?) -> Unit,
    onOpenTab: (String) -> Unit,
    onAdd: () -> Unit,
    onOpenDoc: (Long) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val soon = { Toast.makeText(context, "Coming in an upcoming phase", Toast.LENGTH_SHORT).show() }

    val docs by repo.documents.collectAsState(initial = emptyList())
    val folders by repo.folders.collectAsState(initial = emptyList())
    val folderNames = folders.associate { it.id to it.name }

    val people = buildList {
        add(Person(0L, prefs.name, "Me", prefs.photoPath))
        prefs.family.forEach { add(Person(it.id, it.name, it.relation, it.photo)) }
    }
    var selectedId by rememberSaveable { mutableStateOf(0L) }
    val selected = people.firstOrNull { it.id == selectedId } ?: people.first()

    val mine = docs.filter { it.ownerId == selected.id }
    val soonCount = mine.count { d -> daysLeft(d.expiryDay)?.let { it in 0L..90L } == true }
    val overdueCount = mine.count { d -> daysLeft(d.expiryDay)?.let { it < 0L } == true }
    val weekAgo = System.currentTimeMillis() - 7 * 86_400_000L
    val addedThisWeek = mine.count { it.uploadedAt >= weekAgo }
    val recent = mine.take(3)

    val actions = listOf(
        QuickAction("Add document", onAdd),
        QuickAction("Scan document", soon),
        QuickAction("View all documents") { onViewDocuments(null) },
        QuickAction("Renewal reminders") { onOpenTab("reminders") },
        QuickAction("Official services", soon)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Private · Offline",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colors.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        )
        Spacer(Modifier.height(14.dp))

        HeroCard(
            person = selected,
            summary = "${mine.size} documents · ${soonCount + overdueCount} need attention"
        ) { onViewDocuments(selected.id) }

        SectionTitle("Family")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(people, key = { it.id }) { p ->
                PersonCard(p, p.id == selected.id) { selectedId = p.id }
            }
            item {
                Box(
                    modifier = Modifier
                        .width(112.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, colors.outline, RoundedCornerShape(18.dp))
                        .clickable { onOpenTab("profile") },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "+\nAdd member",
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        SectionTitle("Overview")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${mine.size}", "Documents stored", Modifier.weight(1f))
            StatCard("$soonCount", "Nearing expiry", Modifier.weight(1f), highlighted = true)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("$overdueCount", "Pending renewals", Modifier.weight(1f))
            StatCard("$addedThisWeek", "Added this week", Modifier.weight(1f))
        }

        SectionTitle("Quick actions")
        actions.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEachIndexed { i, action ->
                    QuickCard(rowIndex * 2 + i + 1, action.label, Modifier.weight(1f), action.onClick)
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        SectionTitle("Recent documents")
        if (recent.isEmpty()) {
            Text(
                text = "No documents for ${selected.name} yet. Tap ＋ to add one.",
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceVariant)
                    .padding(16.dp)
            )
        } else {
            recent.forEach { d ->
                DocRow(
                    doc = d,
                    subtitle = "${folderNames[d.folderId] ?: "Other"} · ${ownerName(prefs, d.ownerId)}",
                    onClick = { onOpenDoc(d.id) }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun HeroCard(person: Person, summary: String, onView: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(400.dp)
            .clip(RoundedCornerShape(28.dp))
    ) {
        PhotoFill(
            path = person.photo,
            name = person.name,
            modifier = Modifier.fillMaxSize(),
            initialsSize = 96.sp
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))
                )
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(greeting(), color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            Text(
                person.name,
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                summary,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            )
            Button(onClick = onView) { Text("View documents") }
        }
    }
}

@Composable
private fun PersonCard(person: Person, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .width(112.dp)
            .height(150.dp)
            .clip(shape)
            .then(if (isSelected) Modifier.border(3.dp, colors.primary, shape) else Modifier)
            .clickable(onClick = onClick)
    ) {
        PhotoFill(
            path = person.photo,
            name = person.name,
            modifier = Modifier.fillMaxSize(),
            initialsSize = 36.sp
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(70.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))
                )
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(
                person.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(person.relation, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp)
    )
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val bg = if (highlighted) colors.primary else colors.surfaceVariant
    val number = if (highlighted) colors.onPrimary else colors.primary
    val caption = if (highlighted) colors.onPrimary else colors.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(16.dp)
    ) {
        Text(value, color = number, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = caption, fontSize = 13.sp)
    }
}

@Composable
private fun QuickCard(index: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("0$index", color = colors.primary, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        Text(label, fontSize = 15.sp)
    }
}
