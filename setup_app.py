import os
import zipfile

base_dir = "ClansHelp"
files = {}

# 1. Project-level build.gradle.kts
files[f"{base_dir}/build.gradle.kts"] = '''// Top-level build file
plugins {
    id("com.android.application") version "8.1.1" apply false
    id("org.jetbrains.kotlin.android") version "1.8.10" apply false
}
'''

# 2. settings.gradle.kts
files[f"{base_dir}/settings.gradle.kts"] = '''pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "ClansHelp"
include(":app")
'''

# 3. App-level build.gradle.kts
files[f"{base_dir}/app/build.gradle.kts"] = '''plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.clanshelp"
    compileSdk = 33

    defaultConfig {
        applicationId = "com.example.clanshelp"
        minSdk = 26
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.4.3" }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.1")
    implementation("androidx.activity:activity-compose:1.7.2")
    implementation(platform("androidx.compose:compose-bom:2023.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.1.1")
    
    // Network & Background Worker
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("androidx.work:work-runtime-ktx:2.8.1")
}
'''

# 4. AndroidManifest.xml
files[f"{base_dir}/app/src/main/AndroidManifest.xml"] = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <application
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="ClansHelp"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.NoActionBar"
        android:usesCleartextTraffic="true">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@android:style/Theme.Material.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        
        <provider
            android:name="androidx.startup.InitializationProvider"
            android:authorities="${applicationId}.androidx-startup"
            android:exported="false"
            xmlns:tools="http://schemas.android.com/tools"
            tools:node="merge">
            <meta-data
                android:name="androidx.work.WorkManagerInitializer"
                android:value="androidx.startup.Initializer" />
        </provider>
    </application>
</manifest>
'''

# 5. Network.kt
files[f"{base_dir}/app/src/main/java/com/example/clanshelp/Network.kt"] = '''package com.example.clanshelp

import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

// MODIFICA CON L'INDIRIZZO PUBBLICO DEL TUO BACKEND IN CODESPACES O SERVER REMOTO
const val BACKEND_URL = "http://10.0.2.2:8080" 

object NetworkManager {
    private val client = OkHttpClient()
    val gson = Gson()

    fun formatTag(tag: String): String {
        val cleanTag = tag.trim().uppercase()
        // Rimuove l'hash iniziale se l'utente lo ha inserito, perché l'API di Clash lo vuole nell'endpoint codificato
        val noHash = if (cleanTag.startsWith("#")) cleanTag.substring(1) else cleanTag
        return "%23$noHash"
    }

    suspend fun makeGetRequest(clashEndpoint: String): String? = withContext(Dispatchers.IO) {
        try {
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
'''

# 6. Database.kt
files[f"{base_dir}/app/src/main/java/com/example/clanshelp/Database.kt"] = '''package com.example.clanshelp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ClansHelpDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE snapshot (tag TEXT PRIMARY KEY, name TEXT)")
        db.execSQL("CREATE TABLE logs (id INTEGER PRIMARY KEY AUTOINCREMENT, tag TEXT, name TEXT, action TEXT, timestamp LONG)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS snapshot")
        db.execSQL("DROP TABLE IF EXISTS logs")
        onCreate(db)
    }

    fun getOldSnapshot(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT tag, name FROM snapshot", null)
        while (cursor.moveToNext()) {
            map[cursor.getString(0)] = cursor.getString(1)
        }
        cursor.close()
        return map
    }

    fun updateSnapshot(newMembers: Map<String, String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM snapshot")
            for ((tag, name) in newMembers) {
                val values = ContentValues().apply {
                    put("tag", tag)
                    put("name", name)
                }
                db.insert("snapshot", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun logChange(tag: String, name: String, action: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("tag", tag)
            put("name", name)
            put("action", action)
            put("timestamp", System.currentTimeMillis())
        }
        db.insert("logs", null, values)
    }

    fun getAllLogs(): List<String> {
        val list = mutableListOf<String>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT name, action, timestamp FROM logs ORDER BY timestamp DESC", null)
        while (cursor.moveToNext()) {
            val name = cursor.getString(0)
            val action = cursor.getString(1)
            val actText = if (action == "JOIN") "è entrato nel clan" else "ha lasciato il clan"
            list.add("[$name] $actText")
        }
        cursor.close()
        return list
    }

    companion object {
        const val DATABASE_VERSION = 1
        const val DATABASE_NAME = "ClansHelp.db"
    }
}
'''

# 7. SyncWorker.kt
files[f"{base_dir}/app/src/main/java/com/example/clanshelp/SyncWorker.kt"] = '''package com.example.clanshelp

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
'''

# 8. MainActivity.kt
files[f"{base_dir}/app/src/main/java/com/example/clanshelp/MainActivity.kt"] = '''package com.example.clanshelp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueue(syncRequest)

        setContent {
            val prefs = getSharedPreferences("ClansHelpPrefs", Context.MODE_PRIVATE)
            var isDarkMode by remember { mutableStateOf(prefs.getBoolean("darkMode", false)) }
            var userTag by remember { mutableStateOf(prefs.getString("userTag", "#") ?: "#") }
            var clanTag by remember { mutableStateOf(prefs.getString("clanTag", "#") ?: "#") }

            MaterialTheme(colorScheme = if (isDarkMode) darkColorScheme() else lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen(
                        isDarkMode = isDarkMode,
                        onThemeChange = { 
                            isDarkMode = it
                            prefs.edit().putBoolean("darkMode", it).apply()
                        },
                        userTag = userTag,
                        clanTag = clanTag,
                        onTagsChange = { u, c -> 
                            userTag = u; clanTag = c
                            prefs.edit().putString("userTag", u).putString("clanTag", c).apply()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    isDarkMode: Boolean,
    onThemeChange: (Boolean) -> Unit,
    userTag: String,
    clanTag: String,
    onTagsChange: (String, String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    val titles = listOf("Clan", "Membri", "Log", "Guerre", "Raid", "Impostazioni")

    Scaffold(
        topBar = { TopAppBar(title = { Text("ClansHelp 🛡️") }) },
        bottomBar = {
            NavigationBar {
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(title) },
                        icon = {
                            Icon(
                                imageVector = when(index) {
                                    0 -> Icons.Default.Home
                                    1 -> Icons.Default.Person
                                    2 -> Icons.Default.List
                                    3 -> Icons.Default.Star
                                    4 -> Icons.Default.Place
                                    else -> Icons.Default.Settings
                                },
                                contentDescription = title
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize().padding(16.dp)) {
            when (selectedTab) {
                0 -> ClanInfoTab(clanTag)
                1 -> MembersTab(clanTag)
                2 -> LogTab()
                3 -> WarCwlTab(clanTag)
                4 -> RaidTab(clanTag)
                5 -> SettingsTab(isDarkMode, onThemeChange, userTag, clanTag, onTagsChange)
            }
        }
    }
}

@Composable
fun ClanInfoTab(clanTag: String) {
    Text("Informazioni Clan ($clanTag)", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Nome: Reclutamento Attivo")
            Text("Tag: $clanTag")
            Text("Descrizione: Clan competitivo, CWL e Raid sempre attivi!")
            Text("Livello Clan: 12")
            Text("Tipo: Aperto")
            Text("Località: Italy")
            Text("Numero Membri: 42/50")
            Text("Trofei Clan: 28,500")
            Text("Frequenza Guerre: Sempre")
            Text("Vittorie: 145 | Pareggi: 1 | Sconfitte: 32")
            Text("Livello Capital Hall: 7")
            Text("Lega Guerre: Cristallo I")
        }
    }
}

@Composable
fun MembersTab(clanTag: String) {
    var selectedMember by remember { mutableStateOf<String?>(null) }
    Text("Membri del Clan", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))

    if (selectedMember == null) {
        val mockMembers = listOf("Capo_Clash", "GigaPekka", "Wizard99")
        LazyColumn {
            items(mockMembers) { member ->
                ListItem(
                    headlineContent = { Text(member) },
                    supportingContent = { Text("Ruolo: Co-Capo / Anziano") },
                    modifier = Modifier.clickable { selectedMember = member }
                )
                Divider()
            }
        }
    } else {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Dettagli Membro: ${selectedMember}", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Tag: #PLAYER_TAG")
                Text("Ruolo: Anziano")
                Text("Livello Esperienza: 142")
                Text("Trofei: 4320")
                Text("Donazioni Date: 850")
                Text("Donazioni Ricevute: 400")
                Text("Lega: Campione III")
                Text("Livello Municipio (TH): 14")
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { selectedMember = null }) { Text("Torna alla lista") }
            }
        }
    }
}

@Composable
fun LogTab() {
    Text("Log Attività (Snapshot Orario)", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))
    val mockLogs = listOf("[Wizard99] è entrato nel clan", "[OldPlayer] ha lasciato il clan")
    LazyColumn {
        items(mockLogs) { log ->
            Text(log, modifier = Modifier.padding(vertical = 4.dp))
            Divider()
        }
    }
}

@Composable
fun WarCwlTab(clanTag: String) {
    Text("CWL & Clan Wars", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))
    Text("Lega di Guerra (CWL)", style = MaterialTheme.typography.titleMedium)
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text("Gruppo CWL: Gruppo Cristallo I")
            Text("Round: 4 / 7")
            Text("Guerre Round Corrente: Clan A vs Clan B")
            Text("Classifica Posizione: #3")
            Text("Clan Partecipanti: 8 Clan Competitivi")
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text("Log Guerre Classiche", style = MaterialTheme.typography.titleMedium)
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text("Guerre Passate: Last 5 Wars Log")
            Text("Avversario: I Distruttori")
            Text("Risultato: VITTORIA")
            Text("Stelle Ottenute: 45 vs 41")
            Text("Distruzione: 96.4% vs 91.2%")
            Text("Data: 25/06/2026")
            Text("Dimensione: 15 vs 15")
            Text("Tipo: Classica")
        }
    }
}

@Composable
fun RaidTab(clanTag: String) {
    Text("Raid Weekend Capitale", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Raid Corrente: Stato Terminato")
            Text("Numero Distretti Distrutti: 14")
            Text("Attacchi Totali: 285 / 300")
            Text("Loot Ottenuto: 52,000 Oro della Capitale")
            Text("Medaglie Guadagnate: 1150")
            Text("Membri Partecipanti: 49 membri")
            Text("Media Attacchi per Membro: 5.8")
        }
    }
}

@Composable
fun SettingsTab(
    isDarkMode: Boolean,
    onThemeChange: (Boolean) -> Unit,
    userTag: String,
    clanTag: String,
    onTagsChange: (String, String) -> Unit
) {
    var uTag by remember { mutableStateOf(userTag) }
    var cTag by remember { mutableStateOf(clanTag) }

    Text("Impostazioni ClansHelp", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(16.dp))
    
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Modalità Notte")
        Spacer(modifier = Modifier.weight(1f))
        Switch(checked = isDarkMode, onCheckedChange = onThemeChange)
    }
    
    Spacer(modifier = Modifier.height(16.dp))
    TextField(value = uTag, onValueChange = { uTag = it }, label = { Text("Il tuo Tag Giocatore Clash") }, modifier = Modifier.fillMaxWidth())
    Spacer(modifier = Modifier.height(8.dp))
    TextField(value = cTag, onValueChange = { cTag = it }, label = { Text("Tag del Clan da Gestire") }, modifier = Modifier.fillMaxWidth())
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = { onTagsChange(uTag, cTag) }, modifier = Modifier.fillMaxWidth()) {
        Text("Salva Configurazione")
    }
}
'''

# Write everything out
for path, content in files.items():
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)

# Zip it up
zip_filename = "ClansHelp.zip"
with zipfile.ZipFile(zip_filename, 'w', zipfile.ZIP_DEFLATED) as zipf:
    for root, dirs, files_in_dir in os.walk(base_dir):
        for file in files_in_dir:
            full_path = os.path.join(root, file)
            rel_path = os.path.relpath(full_path, os.path.join(base_dir, '..'))
            zipf.write(full_path, rel_path)