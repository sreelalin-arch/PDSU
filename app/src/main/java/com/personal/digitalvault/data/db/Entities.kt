package com.personal.digitalvault.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders", indices = [Index(value = ["name"], unique = true)])
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long?,
    val createdAt: Long
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["ownerId"]),
        Index(value = ["contentHash"], unique = true)
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val folderId: Long,
    /** 0 = the app owner, otherwise a family member id. */
    val ownerId: Long,
    val storedFile: String,
    val mimeType: String,
    val sizeBytes: Long,
    val contentHash: String,
    val uploadedAt: Long,
    val issueDay: Long?,
    val expiryDay: Long?,
    val extractedText: String?,
    val status: String = "active"
)
