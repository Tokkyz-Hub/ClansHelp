package com.example.clanshelp

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.reflect.TypeToken

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("ClansHelpPrefs", Context.MODE_PRIVATE)
        val clanTag = prefs.getString("clanTag", "") ?: ""
        
        if (clanTag.isEmpty()) return Result.success()

        val formattedTag = NetworkManager.formatTag(clanTag)
        val jsonResponse = NetworkManager.makeGetRequest("/clans/$formattedTag/members") ?: return Result.retry()
        
        try {
            val itemType = object : TypeToken<MemberListResponse>() {}.type
            val responseWrapper: MemberListResponse = NetworkManager.gson.fromJson(jsonResponse, itemType)
            val currentMembersMap = responseWrapper.items.associate { it.tag to it.name }

            val dbHelper = ClansHelpDbHelper(applicationContext)
            val oldMembersMap = dbHelper.getOldSnapshot()

            if (oldMembersMap.isNotEmpty()) {
                for ((tag, name) in currentMembersMap) {
                    if (!oldMembersMap.containsKey(tag)) {
                        dbHelper.logChange(tag, name, "JOIN")
                    }
                }
                for ((tag, name) in oldMembersMap) {
                    if (!currentMembersMap.containsKey(tag)) {
                        dbHelper.logChange(tag, name, "LEAVE")
                    }
                }
            }

            dbHelper.updateSnapshot(currentMembersMap)

        } catch (e: Exception) {
            return Result.failure()
        }

        return Result.success()
    }
}

data class MemberListResponse(val items: List<MemberModel>)
data class MemberModel(val tag: String, val name: String)
