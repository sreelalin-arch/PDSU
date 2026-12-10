package com.personal.digitalvault.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.personal.digitalvault.data.VaultPrefs
import com.personal.digitalvault.data.VaultRepository
import com.personal.digitalvault.util.decodeSampled
import com.personal.digitalvault.util.ownerName
import com.personal.digitalvault.util.statusText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DocumentViewerScreen(
    prefs: VaultPrefs,
    repo: VaultRepository,
    docId: Long,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val docs by repo.documents.collectAsState(initial = emptyList())
    val folders by repo.folders.collectAsState(initial = emptyList())
    val doc = docs.firstOrNull { it.id == docId }
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Spacer(Modifier.weight(1f))
            if (doc != null) {
                TextButton(onClick = { showEdit = true }) { Text("Edit") }
                TextButton(onClick = { showDelete = true }) { Text("Delete") }
            }
        }

        if (doc == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val file = repo.fileOf(doc)
            val ext = doc.storedFile.substringAfterLast('.').lowercase()
            val folderName = folders.firstOrNull { it.id == doc.folderId }?.name ?: "Other Documents"

            Text(
                doc.name,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "$folderName · ${ownerName(prefs, doc.ownerId)}",
                color = colors.onSurfaceVariant,
                fontSize = 13.sp
            )
            Text(statusText(doc.expiryDay), color = colors.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceVariant)
            ) {
                when (ext) {
                    "jpg", "jpeg", "png" -> ImageViewer(file)
                    "pdf" -> PdfViewer(file)
                    else -> Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "This file type can’t be previewed inside the app.",
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = { openExternally(context, file, doc.mimeType) }) {
                            Text("Open with another app")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (showEdit) {
                DocumentFormDialog(
                    title = "Edit document",
                    confirmLabel = "Save",
                    subtitle = null,
                    initialName = doc.name,
                    initialFolderId = doc.folderId,
                    initialOwnerId = doc.ownerId,
                    initialIssueDay = doc.issueDay,
                    initialExpiryDay = doc.expiryDay,
                    folders = folders,
                    prefs = prefs,
                    onDismiss = { showEdit = false },
                    onConfirm = { n, f, o, i, e ->
                        showEdit = false
                        scope.launch {
                            repo.update(
                                doc.copy(name = n, folderId = f, ownerId = o, issueDay = i, expiryDay = e)
                            )
                        }
                    }
                )
            }

            if (showDelete) {
                AlertDialog(
                    onDismissRequest = { showDelete = false },
                    title = { Text("Delete this document?") },
                    text = { Text("“${doc.name}” will be permanently removed from this phone.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showDelete = false
                            scope.launch {
                                repo.delete(doc)
                                onBack()
                            }
                        }) { Text("Delete") }
                    },
                    dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } }
                )
            }
        }
    }
}

@Composable
private fun ImageViewer(file: File) {
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { decodeSampled(file, 2048)?.asImageBitmap() }
    }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val b = bitmap

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (b != null) {
            Image(
                bitmap = b,
                contentDescription = "Document image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        } else {
            CircularProgressIndicator()
        }
    }
}

private class PdfHolder(file: File) {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    private val lock = Mutex()
    val pageCount: Int = renderer.pageCount

    suspend fun render(index: Int, width: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val page = renderer.openPage(index)
                try {
                    val h = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap()
                } finally {
                    page.close()
                }
            }.getOrNull()
        }
    }

    fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@Composable
private fun PdfViewer(file: File) {
    val holder = remember(file) { runCatching { PdfHolder(file) }.getOrNull() }
    DisposableEffect(holder) { onDispose { holder?.close() } }

    if (holder == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "This PDF is protected or couldn’t be displayed.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(holder.pageCount) { index -> PdfPage(holder, index) }
        }
    }
}

@Composable
private fun PdfPage(holder: PdfHolder, index: Int) {
    val bmp by produceState<ImageBitmap?>(null, holder, index) {
        value = holder.render(index, 1080)
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b,
            contentDescription = "Page ${index + 1}",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(b.width.toFloat() / b.height.toFloat())
        )
    } else {
        Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

private fun openExternally(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app on this phone can open this file.", Toast.LENGTH_LONG).show()
    }
}
