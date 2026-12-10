package com.personal.digitalvault

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personal.digitalvault.analysis.DocumentAnalyzer
import com.personal.digitalvault.data.ImportResult
import com.personal.digitalvault.data.PrepareResult
import com.personal.digitalvault.data.PreparedImport
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.ui.screens.DocumentFormDialog
import com.personal.digitalvault.ui.screens.DocumentViewerScreen
import com.personal.digitalvault.ui.screens.DocumentsScreen
import com.personal.digitalvault.ui.screens.HomeScreen
import com.personal.digitalvault.ui.screens.OnboardingScreen
import com.personal.digitalvault.ui.screens.ProfileScreen
import com.personal.digitalvault.ui.theme.VaultTheme
import com.personal.digitalvault.util.PICKER_MIME_TYPES
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = VaultPrefs(applicationContext)
        val repo = VaultRepository(applicationContext)
        setContent {
            VaultTheme(prefs.accent, prefs.mode) {
                if (prefs.name.isBlank()) OnboardingScreen(prefs) else VaultApp(prefs, repo)
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("documents", "Documents", Icons.Filled.List),
    Tab("reminders", "Reminders", Icons.Filled.Notifications),
    Tab("profile", "Profile", Icons.Filled.Person)
)

private fun saveMessage(r: ImportResult): String = when (r) {
    is ImportResult.Saved -> "Saved to your vault."
    ImportResult.NoSpace -> "There isn’t enough free storage on this phone."
    is ImportResult.Failed -> r.message
}

private fun prepareMessage(r: PrepareResult): String = when (r) {
    is PrepareResult.Duplicate -> "This file is already in your vault as “${r.existingName}”."
    is PrepareResult.Unsupported ->
        "This file type isn’t supported. Please use PDF, JPG, PNG, Word or Excel files."
    PrepareResult.NoSpace -> "There isn’t enough free storage on this phone."
    is PrepareResult.Failed -> r.message
    else -> ""
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultApp(prefs: VaultPrefs, repo: VaultRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val folders by repo.folders.collectAsState(initial = emptyList())

    var showSheet by remember { mutableStateOf(false) }
    var ownerFilter by remember { mutableStateOf<Long?>(null) }
    var analyzing by remember { mutableStateOf(false) }
    var prepared by remember { mutableStateOf<PreparedImport?>(null) }
    var rejectedLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { repo.ensureFolders() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            analyzing = true
            scope.launch {
                val result = repo.prepare(uri)
                analyzing = false
                when (result) {
                    is PrepareResult.Ready -> prepared = result.item
                    is PrepareResult.Rejected -> rejectedLabel = result.kind.label
                    else -> Toast.makeText(context, prepareMessage(result), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val pickDocument: () -> Unit = { picker.launch(PICKER_MIME_TYPES) }
    val pickPhoto: () -> Unit = { picker.launch(arrayOf("image/*")) }

    val go: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val toast: (String) -> Unit = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (currentRoute?.startsWith("doc/") != true) {
                FloatingActionButton(
                    onClick = { showSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Filled.Add, contentDescription = "Add") }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            if (tab.route == "documents") ownerFilter = null
                            go(tab.route)
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.background,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(
                    prefs = prefs,
                    repo = repo,
                    onViewDocuments = { owner ->
                        ownerFilter = owner
                        go("documents")
                    },
                    onOpenTab = go,
                    onAdd = pickDocument,
                    onOpenDoc = { id -> navController.navigate("doc/$id") }
                )
            }
            composable("documents") {
                DocumentsScreen(
                    prefs = prefs,
                    repo = repo,
                    ownerFilter = ownerFilter,
                    onClearOwner = { ownerFilter = null },
                    onAdd = pickDocument,
                    onOpen = { id -> navController.navigate("doc/$id") }
                )
            }
            composable("reminders") {
                PlaceholderScreen("Reminders", "Expiry tracking arrives in Phase 6.")
            }
            composable("profile") { ProfileScreen(prefs, repo) }
            composable(
                route = "doc/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                DocumentViewerScreen(
                    prefs = prefs,
                    repo = repo,
                    docId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                Text("Add to vault", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                SheetRow("Scan with camera") {
                    showSheet = false
                    toast("Scanner arrives in Phase 5")
                }
                SheetRow("Upload a file") {
                    showSheet = false
                    pickDocument()
                }
                SheetRow("Choose a photo") {
                    showSheet = false
                    pickPhoto()
                }
            }
        }
    }

    if (analyzing) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Reading document…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(Modifier.width(16.dp))
                    Text("Checking it safely on this phone. Nothing leaves your device.")
                }
            }
        )
    }

    rejectedLabel?.let { label ->
        AlertDialog(
            onDismissRequest = { rejectedLabel = null },
            title = { Text("Not saved, for your safety") },
            text = {
                Text(
                    "This file appears to contain $label. The vault doesn’t store documents " +
                        "with banking PINs, CVVs, OTPs or passwords. Nothing was saved and the " +
                        "file was discarded."
                )
            },
            confirmButton = { TextButton(onClick = { rejectedLabel = null }) { Text("OK") } }
        )
    }

    val item = prepared
    if (item != null && folders.isNotEmpty()) {
        val a = item.analysis
        val folderId = folders.firstOrNull { it.name == a.folderName }?.id ?: folders.first().id
        val people = listOf(0L to prefs.name) + prefs.family.map { it.id to it.name }
        val ownerId = DocumentAnalyzer.matchOwner(a.holderName, people) ?: 0L
        val notice = buildString {
            if (a.typeLabel != null) append("Detected: ${a.typeLabel}") else append("Couldn’t identify the document type")
            if (!a.confident) append(". Please check the category.")
            if (a.holderName != null) append("\nName found: ${a.holderName}")
            if (a.text.isBlank()) append("\nNo readable text was found, so please check the details.")
        }
        DocumentFormDialog(
            title = "Add document",
            confirmLabel = "Save",
            subtitle = item.displayName,
            initialName = a.suggestedName,
            initialFolderId = folderId,
            initialOwnerId = ownerId,
            initialIssueDay = a.issueDay,
            initialExpiryDay = a.expiryDay,
            folders = folders,
            prefs = prefs,
            notice = notice,
            onDismiss = {
                repo.discard(item)
                prepared = null
            },
            onConfirm = { name, folder, owner, issue, expiry ->
                prepared = null
                scope.launch {
                    val result = repo.commit(item, name, folder, owner, issue, expiry)
                    Toast.makeText(context, saveMessage(result), Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

@Composable
private fun SheetRow(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp)
    )
}

@Composable
fun PlaceholderScreen(title: String, note: String) {
    Box(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
