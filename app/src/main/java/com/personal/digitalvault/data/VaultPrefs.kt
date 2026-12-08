package com.personal.digitalvault.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.digitalvault.ui.theme.Accent
import com.personal.digitalvault.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class FamilyMember(
    val id: Long,
    val name: String,
    val relation: String,
    val photo: String?
)

class VaultPrefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)

    var name by mutableStateOf(sp.getString("name", "") ?: "")
        private set
    var photoPath by mutableStateOf<String?>(sp.getString("photo", null))
        private set
    var accent by mutableStateOf(
        Accent.entries.firstOrNull { it.name == sp.getString("accent", "Orange") } ?: Accent.Orange
    )
        private set
    var mode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == sp.getString("mode", "Dark") } ?: ThemeMode.Dark
    )
        private set

    val family = mutableStateListOf<FamilyMember>().apply { addAll(readFamily()) }

    private fun readFamily(): List<FamilyMember> = try {
        val arr = JSONArray(sp.getString("family", "[]"))
        List(arr.length()) {
            val o = arr.getJSONObject(it)
            FamilyMember(
                o.getLong("id"),
                o.getString("name"),
                o.getString("relation"),
                o.optString("photo", "").ifEmpty { null }
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun persistFamily() {
        val arr = JSONArray()
        family.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("relation", it.relation)
                    .put("photo", it.photo ?: "")
            )
        }
        sp.edit().putString("family", arr.toString()).apply()
    }

    fun addFamily(memberName: String, relation: String, photo: String?) {
        family.add(FamilyMember(System.currentTimeMillis(), memberName.trim(), relation, photo))
        persistFamily()
    }

    fun updateFamily(id: Long, memberName: String, relation: String, photo: String?) {
        val i = family.indexOfFirst { it.id == id }
        if (i >= 0) {
            val old = family[i].photo
            if (old != null && old != photo) File(old).delete()
            family[i] = FamilyMember(id, memberName.trim(), relation, photo)
            persistFamily()
        }
    }

    fun removeFamily(id: Long) {
        family.firstOrNull { it.id == id }?.photo?.let { File(it).delete() }
        family.removeAll { it.id == id }
        persistFamily()
    }

    fun saveName(value: String) {
        name = value.trim()
        sp.edit().putString("name", name).apply()
    }

    fun savePhoto(path: String) {
        photoPath?.let { if (it != path) File(it).delete() }
        photoPath = path
        sp.edit().putString("photo", path).apply()
    }

    fun removePhoto() {
        photoPath?.let { File(it).delete() }
        photoPath = null
        sp.edit().remove("photo").apply()
    }

    fun saveAccent(value: Accent) {
        accent = value
        sp.edit().putString("accent", value.name).apply()
    }

    fun saveMode(value: ThemeMode) {
        mode = value
        sp.edit().putString("mode", value.name).apply()
    }
}
