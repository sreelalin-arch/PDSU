package com.personal.digitalvault.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.personal.digitalvault.data.VaultPrefs
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val DEFAULT_FOLDERS = listOf(
    "Personal Identity", "Government Documents", "Education", "Employment",
    "Financial Documents", "Property Documents", "Vehicle Documents", "Insurance",
    "Medical Documents", "Family Documents", "Certificates", "Other Documents"
)

val PICKER_MIME_TYPES = arrayOf(
    "application/pdf",
    "image/jpeg",
    "image/png",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
)

/** Suggests a folder from the file name. Phase 4 replaces this with OCR-based detection. */
fun guessFolderName(fileName: String): String {
    val n = fileName.lowercase()
    val words = n.split(Regex("[^a-z0-9]+"))
    fun has(vararg keys: String) = keys.any { n.contains(it) }
    fun word(vararg keys: String) = keys.any { it in words }
    return when {
        has("insur", "policy") -> "Insurance"
        has("vehicle", "licen", "driving", "registration") || word("rc") -> "Vehicle Documents"
        has("medic", "prescri", "health", "hospital") -> "Medical Documents"
        has("degree", "marksheet", "school", "college", "transcript") -> "Education"
        has("salary", "offer", "employ", "payslip") -> "Employment"
        has("bank", "statement", "invoice", "loan") || word("itr", "tax") -> "Financial Documents"
        has("property", "deed", "land") -> "Property Documents"
        has("aadhaar", "aadhar", "passport", "voter") || word("pan", "id") -> "Personal Identity"
        has("birth", "marriage", "family") -> "Family Documents"
        has("certificate") -> "Certificates"
        else -> "Other Documents"
    }
}

fun ownerName(prefs: VaultPrefs, ownerId: Long): String =
    if (ownerId == 0L) prefs.name
    else prefs.family.firstOrNull { it.id == ownerId }?.name ?: "Former member"

fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

fun daysLeft(expiryDay: Long?): Long? = expiryDay?.let { it - todayEpochDay() }

fun formatDay(day: Long): String =
    LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("d MMM yyyy"))

private fun plural(n: Long) = if (n == 1L) "1 day" else "$n days"

fun statusText(expiryDay: Long?): String {
    val d = daysLeft(expiryDay) ?: return "No expiry date"
    return when {
        d < 0 -> "Expired ${plural(-d)} ago"
        d == 0L -> "Expires today"
        d <= 90 -> "Expires in ${plural(d)}"
        else -> "Valid until ${formatDay(expiryDay!!)}"
    }
}

/** Decodes an image no larger than maxDim and applies its EXIF rotation. */
fun decodeSampled(file: File, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
    val bmp = BitmapFactory.decodeFile(
        file.path,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null
    val orientation = runCatching {
        ExifInterface(file.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    return if (degrees != 0f) {
        Bitmap.createBitmap(
            bmp, 0, 0, bmp.width, bmp.height,
            Matrix().apply { postRotate(degrees) }, true
        )
    } else bmp
}
