package com.personal.digitalvault.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.ui.components.Avatar
import com.personal.digitalvault.ui.components.rememberPhotoPicker
import com.personal.digitalvault.ui.theme.Accent
import com.personal.digitalvault.ui.theme.ThemeMode
import com.personal.digitalvault.util.defaultShortcutLabel
import com.personal.digitalvault.util.pinShortcut

@Composable
fun ProfileScreen(prefs: VaultPrefs, repo: VaultRepository) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val pickPhoto = rememberPhotoPicker { path -> prefs.savePhoto(path) }
    var nameField by remember { mutableStateOf(prefs.name) }
    var label by remember { mutableStateOf(defaultShortcutLabel(prefs.name)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Profile", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(prefs, 80.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                OutlinedButton(onClick = pickPhoto) { Text("Change photo") }
                if (prefs.photoPath != null) {
                    TextButton(onClick = { prefs.removePhoto() }) { Text("Remove photo") }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = nameField,
            onValueChange = { nameField = it },
            label = { Text("Full name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                prefs.saveName(nameField)
                Toast.makeText(context, "Name saved", Toast.LENGTH_SHORT).show()
            },
            enabled = nameField.isNotBlank() && nameField.trim() != prefs.name
        ) { Text("Save name") }

        Heading("Appearance")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Accent.entries.forEach { accent ->
                val selected = prefs.accent == accent
                Spacer(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.color)
                        .then(
                            if (selected) Modifier.border(3.dp, colors.onBackground, CircleShape)
                            else Modifier
                        )
                        .clickable { prefs.saveAccent(accent) }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                if (prefs.mode == mode) {
                    Button(onClick = { prefs.saveMode(mode) }) { Text(mode.name) }
                } else {
                    OutlinedButton(onClick = { prefs.saveMode(mode) }) { Text(mode.name) }
                }
            }
        }

        FamilySection(prefs, repo)

        Heading("Home-screen shortcut")
        Text(
            "Adds an icon to your home screen with the label below. " +
                "The original app icon stays in your app list.",
            color = colors.onSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Shortcut label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val ok = pinShortcut(context, label.trim())
                val msg = if (ok) "Confirm the shortcut on your screen"
                else "Your launcher doesn’t support pinned shortcuts"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            },
            enabled = label.isNotBlank()
        ) { Text("Add to home screen") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp)
    )
}
