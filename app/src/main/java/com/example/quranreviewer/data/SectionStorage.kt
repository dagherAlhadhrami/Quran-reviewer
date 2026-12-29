package com.example.quranreviewer.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class SectionStorage(context: Context) {

    private val prefs = context.getSharedPreferences("quran_reviewer_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun savePages(pages: List<MemorizedPage>) {
        prefs.edit().putString("pages", gson.toJson(pages)).apply()
    }

    fun loadPages(): List<MemorizedPage> {
        val json = prefs.getString("pages", null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<MemorizedPage>>() {}.type
            val pages: List<MemorizedPage> = gson.fromJson(json, type) ?: emptyList()
            pages.map { it.withFixedRange() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveMemorizationTarget(target: MemorizationTarget?) {
        if (target == null) {
            prefs.edit().remove("memorize_target").apply()
        } else {
            prefs.edit().putString("memorize_target", gson.toJson(target)).apply()
        }
    }

    fun loadMemorizationTarget(): MemorizationTarget? {
        val json = prefs.getString("memorize_target", null) ?: return null
        return try {
            gson.fromJson(json, MemorizationTarget::class.java)?.withFixedRange()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Replaces all stored progress in a single commit. Used by backup restore: two separate
     * apply() calls could leave a half-restored state if the process dies between them.
     */
    fun replaceAll(pages: List<MemorizedPage>, target: MemorizationTarget?) {
        val editor = prefs.edit().putString("pages", gson.toJson(pages))
        if (target == null) {
            editor.remove("memorize_target")
        } else {
            editor.putString("memorize_target", gson.toJson(target))
        }
        editor.apply()
    }
}
