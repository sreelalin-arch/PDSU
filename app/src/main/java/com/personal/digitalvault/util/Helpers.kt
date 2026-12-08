package com.personal.digitalvault.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.personal.digitalvault.MainActivity
import com.personal.digitalvault.R
import java.io.File
import java.util.Calendar

fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

fun defaultShortcutLabel(name: String): String {
    val first = name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    return if (first.isEmpty()) "My Vault" else "$first’s Vault"
}

/** Copies the chosen photo into private app storage, downsized. Returns the new path or null. */
fun importPhoto(context: Context, uri: Uri): String? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    var sample = 1
    while (bounds.outWidth / sample > 1024) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, opts)
    }
    if (bmp == null) {
        null
    } else {
        val file = File(context.filesDir, "photo_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        file.absolutePath
    }
} catch (e: Exception) {
    null
}

/** Asks Android to pin a home-screen shortcut with a custom label. */
fun pinShortcut(context: Context, label: String): Boolean {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
    val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher) ?: return false
    val intent = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
    val info = ShortcutInfoCompat.Builder(context, "vault_launcher")
        .setShortLabel(label)
        .setLongLabel(label)
        .setIcon(IconCompat.createWithBitmap(drawable.toBitmap(192, 192)))
        .setIntent(intent)
        .build()
    return ShortcutManagerCompat.requestPinShortcut(context, info, null)
}
