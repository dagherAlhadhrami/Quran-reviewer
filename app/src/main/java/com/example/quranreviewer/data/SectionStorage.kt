package com.example.quranreviewer.data

import android.content.Context
import android.content.SharedPreferences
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

    fun savePlan(plan: List<MemorizationTarget>) {
        prefs.edit().putPlan(plan).apply()
    }

    fun loadPlan(): List<MemorizationTarget> = try {
        val json = prefs.getString("memorize_plan", null)
        val plan: List<MemorizationTarget> = if (json != null) {
            gson.fromJson(json, Array<MemorizationTarget>::class.java).toList()
        } else {
            // Version 1.0 stored a single target.
            prefs.getString("memorize_target", null)
                ?.let { listOf(gson.fromJson(it, MemorizationTarget::class.java)) }
                ?: emptyList()
        }
        plan.map { it.withFixedRange() }
    } catch (e: Exception) {
        emptyList()
    }

    private fun SharedPreferences.Editor.putPlan(plan: List<MemorizationTarget>) =
        putString("memorize_plan", gson.toJson(plan)).remove("memorize_target")

    /**
     * Replaces all stored progress in a single commit. Used by backup restore: two separate
     * apply() calls could leave a half-restored state if the process dies between them.
     */
    fun replaceAll(pages: List<MemorizedPage>, plan: List<MemorizationTarget>) {
        prefs.edit().putString("pages", gson.toJson(pages)).putPlan(plan).apply()
    }
}
