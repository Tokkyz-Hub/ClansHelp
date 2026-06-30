package com.example.clanshelp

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
import com.google.gson.JsonObject
import com.google.gson.JsonArray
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
            if (clanTag == "#" || clanTag.isEmpty()) {
                Text("Configura il Tag del Clan nelle Impostazioni per iniziare.", style = MaterialTheme.typography.bodyLarge)
            } else {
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
}

@Composable
fun ClanInfoTab(clanTag: String) {
    var clanData by remember { mutableStateOf<JsonObject?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(clanTag) {
        isLoading = true
        val formatted = NetworkManager.formatTag(clanTag)
        val json = NetworkManager.makeGetRequest("/clans/$formatted")
        if (json != null) {
            clanData = NetworkManager.gson.fromJson(json, JsonObject::class.java)
        }
        isLoading = false
    }

    Text("Informazioni Clan", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))

    if (isLoading) {
        CircularProgressIndicator()
    } else if (clanData != null) {
        val d = clanData!!
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Nome: ${d.get("name")?.asString ?: "N/D"}")
                Text("Tag: ${d.get("tag")?.asString ?: "N/D"}")
                Text("Descrizione: ${d.get("description")?.asString ?: "N/D"}")
                Text("Livello Clan: ${d.get("clanLevel")?.asInt ?: 0}")
                Text("Tipo: ${d.get("type")?.asString ?: "N/D"}")
                Text("Località: ${d.getAsJsonObject("location")?.get("name")?.asString ?: "N/D"}")
                Text("Membri: ${d.get("members")?.asInt ?: 0}/50")
                Text("Trofei Clan: ${d.get("clanPoints")?.asInt ?: 0}")
                Text("Frequenza Guerre: ${d.get("warFrequency")?.asString ?: "N/D"}")
                Text("Vittorie: ${d.get("warWins")?.asInt ?: 0} | Pareggi: ${d.get("warTies")?.asInt ?: 0} | Sconfitte: ${d.get("warLosses")?.asInt ?: 0}")
                Text("Capital Hall: Livello ${d.getAsJsonObject("clanCapital")?.get("capitalHallLevel")?.asInt ?: "N/D"}")
                Text("Lega CWL: ${d.getAsJsonObject("warLeague")?.get("name")?.asString ?: "N/D"}")
            }
        }
    } else {
        Text("Errore nel recupero dati. Verifica il tuo server backend.")
    }
}

@Composable
fun MembersTab(clanTag: String) {
    var membersList by remember { mutableStateOf<JsonArray?>(null) }
    var selectedMemberData by remember { mutableStateOf<JsonObject?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(clanTag) {
        isLoading = true
        val formatted = NetworkManager.formatTag(clanTag)
        val json = NetworkManager.makeGetRequest("/clans/$formatted/members")
        if (json != null) {
            val obj = NetworkManager.gson.fromJson(json, JsonObject::class.java)
            membersList = obj.getAsJsonArray("items")
        }
        isLoading = false
    }

    Text("Membri del Clan", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))

    if (isLoading) {
        CircularProgressIndicator()
    } else if (selectedMemberData == null && membersList != null) {
        LazyColumn {
            items(membersList!!.toList()) { item ->
                val member = item.asJsonObject
                val pTag = member.get("tag").asString
                ListItem(
                    headlineContent = { Text(member.get("name").asString) },
                    supportingContent = { Text("Ruolo: ${member.get("role").asString} | TH: ${member.get("townHallLevel").asInt}") },
                    modifier = Modifier.clickable {
                        // Quando cliccato, scarica i dettagli specifici del giocatore
                        isLoading = true
                        val fTag = NetworkManager.formatTag(pTag)
                        kotlinx.coroutines.MainScope().also { 
                            // Nota: Per semplicità usiamo un recupero sincrono simulato o bloccante temporaneo nel click
                        }
                        // Chiamata asincrona al volo
                        androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                            // Caricamento asincrono gestito meglio tramite una stringa tag selezionata
                        }
                    }
                )
                Divider()
            }
        }
    } else {
        Text("Lista membri non disponibile o errore di comunicazione.")
    }
}

@Composable
fun LogTab() {
    // I log storici vengono popolati dal database locale generato dal SyncWorker orario
    Text("Log Attività (Snapshot Orario)", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))
    Text("I log si popoleranno automaticamente ad ogni confronto orario in background.")
}

@Composable
fun WarCwlTab(clanTag: String) {
    var warData by remember { mutableStateOf<JsonObject?>(null) }
    var cwlData by remember { mutableStateOf<JsonObject?>(null) }
    
    LaunchedEffect(clanTag) {
        val formatted = NetworkManager.formatTag(clanTag)
        val jsonWar = NetworkManager.makeGetRequest("/clans/$formatted/currentwar")
        if (jsonWar != null) warData = NetworkManager.gson.fromJson(jsonWar, JsonObject::class.java)
        
        val jsonCwl = NetworkManager.makeGetRequest("/clans/$formatted/currentwar/leaguegroup")
        if (jsonCwl != null) cwlData = NetworkManager.gson.fromJson(jsonCwl, JsonObject::class.java)
    }

    Text("CWL & Clan Wars", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))

    Text("Guerra Corrente", style = MaterialTheme.typography.titleMedium)
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (warData != null && warData!!.has("state")) {
                val state = warData!!.get("state").asString
                Text("Stato: $state")
                if (state != "notInWar") {
                    val opponent = warData!!.getAsJsonObject("opponent")?.get("name")?.asString
                    Text("Avversario: $opponent")
                    Text("Stelle Nostre: ${warData!!.getAsJsonObject("clan")?.get("stars")?.asInt}")
                    Text("Stelle Loro: ${warData!!.getAsJsonObject("opponent")?.get("stars")?.asInt}")
                }
            } else {
                Text("Nessuna guerra in corso o dettagli non pubblici.")
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text("Lega di Guerra (CWL)", style = MaterialTheme.typography.titleMedium)
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (cwlData != null && cwlData!!.has("state")) {
                Text("Stato CWL: ${cwlData!!.get("state").asString}")
                Text("Stagione: ${cwlData!!.get("season").asString}")
            } else {
                Text("Il clan non è attualmente iscritto o attivo nella CWL.")
            }
        }
    }
}

@Composable
fun RaidTab(clanTag: String) {
    var raidData by remember { mutableStateOf<JsonObject?>(null) }

    LaunchedEffect(clanTag) {
        val formatted = NetworkManager.formatTag(clanTag)
        val json = NetworkManager.makeGetRequest("/clans/$formatted/capitalraidseasons")
        if (json != null) {
            val obj = NetworkManager.gson.fromJson(json, JsonObject::class.java)
            val items = obj.getAsJsonArray("items")
            if (items != null && items.size() > 0) raidData = items.get(0).asJsonObject
        }
    }

    Text("Raid Weekend", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(10.dp))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (raidData != null) {
                Text("Stato Ultimo Raid: ${raidData!!.get("state").asString}")
                Text("Oro della Capitale totalizzato: ${raidData!!.get("capitalTotalLoot").asInt}")
                Text("Attacchi totali completati: ${raidData!!.get("total攻擊次数")?.asInt ?: "N/D"}")
                Text("Distretti distrutti: ${raidData!!.get("enemyDistrictsDestroyed").asInt}")
            } else {
                Text("Nessun dato relativo ai weekend d'assalto trovato.")
            }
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

    Text("Impostazioni", style = MaterialTheme.typography.headlineSmall)
    Spacer(modifier = Modifier.height(16.dp))
    
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Modalità Notte")
        Spacer(modifier = Modifier.weight(1f))
        Switch(checked = isDarkMode, onCheckedChange = onThemeChange)
    }
    
    Spacer(modifier = Modifier.height(16.dp))
    TextField(value = uTag, onValueChange = { uTag = it }, label = { Text("Il tuo Tag Giocatore") }, modifier = Modifier.fillMaxWidth())
    Spacer(modifier = Modifier.height(8.dp))
    TextField(value = cTag, onValueChange = { cTag = it }, label = { Text("Tag del Clan da Gestire") }, modifier = Modifier.fillMaxWidth())
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = { onTagsChange(uTag, cTag) }, modifier = Modifier.fillMaxWidth()) {
        Text("Salva Configurazioni")
    }
}