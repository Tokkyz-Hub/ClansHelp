package com.example.clanshelp

import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// INSERISCI QUI L'URL DEL TUO SERVER NODE.JS (Es. l'URL pubblico di Codespaces o "http://10.0.2.2:8080" su emulatore)
const val BACKEND_URL = "https://clansbackend.onrender.com"

object NetworkManager {
    private val client = OkHttpClient()
    val gson = Gson()

    // Formatta il tag rimuovendo l'# e anteponendo %23 per l'endpoint
    fun formatTag(tag: String): String {
        val cleanTag = tag.trim().uppercase()
        val noHash = if (cleanTag.startsWith("#")) cleanTag.substring(1) else cleanTag
        return "%23$noHash"
    }

    suspend fun makeGetRequest(clashEndpoint: String): String? = withContext(Dispatchers.IO) {
        try {
            // Genera la query string: es. BACKEND_URL/proxy?endpoint=/clans/%23XYZ
            val urlCompleto = "$BACKEND_URL/proxy?endpoint=$clashEndpoint"
            val request = Request.Builder().url(urlCompleto).build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}