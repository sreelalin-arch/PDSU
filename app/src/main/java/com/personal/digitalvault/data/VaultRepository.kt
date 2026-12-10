package com.personal.digitalvault.data

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room.Room
import com.personal.digitalvault.analysis.Analysis
import com.personal.digitalvault.analysis.DocumentAnalyzer
import com.personal.digitalvault.analysis.SensitiveKind
import com.personal.digitalvault.analysis.TextExtractor
import com.personal.digitalvault.data.db.DocumentEntity
import com.personal.digitalvault.data.db.FolderEntity
import com.personal.digitalvault.data.db.VaultDatabase
import com.personal.digitalvault.util.DEFAULT_FOLDERS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID

/** A file that has been copied to a temporary spot and analysed, but not yet saved. */
class PreparedImport(
    val file: File,
    val ext: String,
    val hash: String,
    val analysis: Analysis,
    val displayName: String
)

sealed class PrepareResult {
    data class Ready(val item: PreparedImport) : PrepareResult()
    data class Rejected(val kind: SensitiveKind) : PrepareResult()
    data class Duplicate(val existingName: String) : PrepareResult()
    data class Unsupported(val extension: String) : PrepareResult()
    object NoSpace : PrepareResult()
    data class Failed(val message: String) : PrepareResult()
}

sealed class ImportResult {
    data class Saved(val id: Long) : ImportResult()
    object NoSpace : ImportResult()
    data class Failed(val message: String) : ImportResult()
}

class VaultRepository(context: Context) {
    private val app = context.applicationContext
    private val db = Room.databaseBuilder(app, VaultDatabase::class.java, "vault.db").build()
    private val folderDao = db.folderDao()
    private val docDao = db.documentDao()
    private val vaultDir = File(app.filesDir, "vault").apply { mkdirs() }
    private val importDir = File(app.cacheDir, "import")

    val folders: Flow<List<FolderEntity>> = folderDao.observeAll()
    val documents: Flow<List<DocumentEntity>> = docDao.observeAll()

    suspend fun ensureFolders() = withContext(Dispatchers.IO) {
        // Wipe any leftover temporary import files (e.g. from an interrupted import).
        importDir.listFiles()?.forEach { it.delete() }
        if (folderDao.count() == 0) {
            val now = System.currentTimeMillis()
            folderDao.insertAll(
                DEFAULT_FOLDERS.map { FolderEntity(name = it, parentId = null, createdAt = now) }
            )
        }
    }

    fun fileOf(doc: DocumentEntity): File = File(vaultDir, doc.storedFile)

    fun displayName(uri: Uri): String? = try {
        app.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i) else null
            } else null
        }
    } catch (e: Exception) {
        null
    }

    suspend fun countByOwner(ownerId: Long): Int = withContext(Dispatchers.IO) {
        docDao.countByOwner(ownerId)
    }

    suspend fun update(doc: DocumentEntity) = withContext(Dispatchers.IO) { docDao.update(doc) }

    suspend fun delete(doc: DocumentEntity) = withContext(Dispatchers.IO) {
        docDao.delete(doc)
        fileOf(doc).delete()
    }

    /**
     * Step 1: copy the picked file to a temporary spot, read it (OCR), screen it for banking
     * secrets and analyse it. Nothing is saved. Rejected or failed files are deleted at once.
     */
    suspend fun prepare(uri: Uri): PrepareResult = withContext(Dispatchers.IO) {
        val original = displayName(uri) ?: "document"
        val ext = original.substringAfterLast('.', "").lowercase()
        if (ext !in ALLOWED) return@withContext PrepareResult.Unsupported(ext)

        importDir.mkdirs()
        val temp = File(importDir, "tmp_${UUID.randomUUID()}")
        var keep = false
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = app.contentResolver.openInputStream(uri)
                ?: return@withContext PrepareResult.Failed("Couldn’t open that file.")
            input.use { ins ->
                DigestInputStream(ins, digest).use { din ->
                    temp.outputStream().use { out -> din.copyTo(out) }
                }
            }
            if (temp.length() == 0L) return@withContext PrepareResult.Failed("That file is empty.")

            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            docDao.findByHash(hash)?.let {
                return@withContext PrepareResult.Duplicate(it.name)
            }
            validate(temp, ext)?.let { return@withContext PrepareResult.Failed(it) }

            val text = TextExtractor.extract(temp, ext)
            val sensitive = DocumentAnalyzer.findSensitive(text + "\n" + original)
            if (sensitive != null) return@withContext PrepareResult.Rejected(sensitive)

            val analysis = DocumentAnalyzer.analyze(text, original)
            keep = true
            PrepareResult.Ready(PreparedImport(temp, ext, hash, analysis, original))
        } catch (e: IOException) {
            val msg = e.message.orEmpty()
            if (msg.contains("ENOSPC") || msg.contains("No space left")) PrepareResult.NoSpace
            else PrepareResult.Failed("Couldn’t read that file. Please try again.")
        } catch (e: SecurityException) {
            PrepareResult.Failed("Permission to read that file was denied.")
        } catch (e: Exception) {
            PrepareResult.Failed("Something went wrong while reading the file. Please try again.")
        } finally {
            if (!keep) temp.delete()
        }
    }

    /** Step 2: the user confirmed the details, so save the file and its information. */
    suspend fun commit(
        item: PreparedImport,
        name: String,
        folderId: Long,
        ownerId: Long,
        issueDay: Long?,
        expiryDay: Long?
    ): ImportResult = withContext(Dispatchers.IO) {
        val stored = "${UUID.randomUUID()}.${item.ext}"
        val dest = File(vaultDir, stored)
        try {
            item.file.copyTo(dest)
            val id = docDao.insert(
                DocumentEntity(
                    name = name,
                    folderId = folderId,
                    ownerId = ownerId,
                    storedFile = stored,
                    mimeType = mimeFor(item.ext),
                    sizeBytes = dest.length(),
                    contentHash = item.hash,
                    uploadedAt = System.currentTimeMillis(),
                    issueDay = issueDay,
                    expiryDay = expiryDay,
                    extractedText = item.analysis.text.ifBlank { null }
                )
            )
            ImportResult.Saved(id)
        } catch (e: IOException) {
            dest.delete()
            val msg = e.message.orEmpty()
            if (msg.contains("ENOSPC") || msg.contains("No space left")) ImportResult.NoSpace
            else ImportResult.Failed("Couldn’t save the file. Please pick it again.")
        } catch (e: Exception) {
            dest.delete()
            ImportResult.Failed("Couldn’t save the file. Please pick it again.")
        } finally {
            item.file.delete()
        }
    }

    /** The user cancelled: remove the temporary copy. */
    fun discard(item: PreparedImport) {
        item.file.delete()
    }

    private fun validate(file: File, ext: String): String? = when (ext) {
        "jpg", "jpeg", "png" -> {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, o)
            if (o.outWidth <= 0 || o.outHeight <= 0) "This image couldn’t be read. It may be damaged."
            else null
        }
        "pdf" -> try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).close()
            }
            null
        } catch (e: SecurityException) {
            null // password-protected: store it, it just can't be previewed
        } catch (e: Exception) {
            "This PDF couldn’t be opened. It may be damaged."
        }
        else -> null
    }

    companion object {
        val ALLOWED = setOf("pdf", "jpg", "jpeg", "png", "doc", "docx", "xls", "xlsx")

        fun mimeFor(ext: String): String = when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "application/octet-stream"
        }
    }
}
