package com.example.clanshelp

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.io.BufferedReader
import java.io.InputStreamReader
import org.json.JSONObject

// Palette di Colori Cyber/Dark
val DarkBackground = Color(0xFF121318)
val SurfaceColor = Color(0xFF1E2027)
val PrimaryNeon = Color(0xFF4785FF)
val AccentCyan = Color(0xFF00E5FF)
val TextWhite = Color(0xFFF0F4F8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = DarkBackground,
                    surface = SurfaceColor,
                    primary = PrimaryNeon,
                    secondary = AccentCyan
                )
            ) {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val sharedPreferences = remember { context.getSharedPreferences("ClansHelpPrefs", Context.MODE_PRIVATE) }
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentSection by remember { mutableStateOf("Dashboard") }
    
    var clanTagInput by remember { mutableStateOf(sharedPreferences.getString("clan_tag", "") ?: "") }
    var savedTag by remember { mutableStateOf(sharedPreferences.getString("clan_tag", "Nessuno") ?: "Nessuno") }
    
    // Stati per i dati dal server
    var serverResponse by remember { mutableStateOf("Nessun dato caricato. Premi il tasto in basso per aggiornare.") }
    var isLoading by remember { mutableStateOf(false) }

    // Funzione per recuperare i dati dal tuo server Render
    fun fetchClanData(tag: String) {
        if (tag == "Nessuno" || tag.isEmpty()) {
            serverResponse = "Inserisci prima un tag valido nelle Impostazioni!"
            return
        }
        isLoading = true
        scope.launch(Dispatchers.IO) {
            try {
                // Rimuove il simbolo # se presente per l'URL, o gestisce la codifica
                val cleanTag = tag.replace("#", "")
                // Modifica questo endpoint in base a come risponde il tuo server (es. /api/clan o /clan)
                val url = URL("https://clansbackend.onrender.com/clan/$cleanTag") 
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val reader = BufferedReader(InputStreamReader(connection.inputStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        response.append(line)
                    }
                    reader.close()
                    
                    withContext(Dispatchers.Main) {
                        serverResponse = response.toString()
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        serverResponse = "Errore del Server: Codice $responseCode"
                        isLoading = false
                    }
                }
            connection.disconnect()
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    serverResponse = "Impossibile connettersi a Render: ${e.localizedMessage}\nNota: I server gratuiti di Render vanno in modalità 'sonno' se inutilizzati, potrebbero servire fino a 50 secondi per risvegliarsi."
                    isLoading = false
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SurfaceColor,
                modifier = Modifier.width(280.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrimaryNeon)
                        .padding(24.dp)
                ) {
                    Text("ClansHelp Menu", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
                listOf("Dashboard", "Impostazioni").forEach { area ->
                    NavigationDrawerItem(
                        label = { Text(area, color = TextWhite, fontSize = 16.sp) },
                        selected = currentSection == area,
                        onClick = {
                            currentSection = area
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = PrimaryNeon.copy(alpha = 0.2f),
                            unselectedContainerColor = Color.Transparent
                        )
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentSection, fontWeight = FontWeight.SemiBold, color = TextWhite) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = TextWhite)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceColor)
                )
            },
            floatingActionButton = {
                if (currentSection == "Dashboard") {
                    FloatingActionButton(
                        onClick = { fetchClanData(savedTag) },
                        containerColor = PrimaryNeon,
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Aggiorna")
                    }
                }
            },
            containerColor = DarkBackground
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
            ) {
                when (currentSection) {
                    "Dashboard" -> DashboardScreen(savedTag, serverResponse, isLoading)
                    "Impostazioni" -> SettingsScreen(
                        currentTag = clanTagInput,
                        onTagChange = { clanTagInput = it },
                        onSave = {
                            sharedPreferences.edit().putString("clan_tag", clanTagInput).apply()
                            savedTag = if (clanTagInput.isEmpty()) "Nessuno" else clanTagInput
                            Toast.makeText(context, "Tag Salvato!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(clanTag: String, serverData: String, isLoading: Boolean) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Tag Clan Attivo", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = clanTag, color = TextWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        item {
            AnimatedVisibility(visible = isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentCyan)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Dati dal tuo Server Render", color = PrimaryNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = serverData, color = TextWhite, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTag: String,
    onTagChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Configura i tuoi identificativi", color = TextWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

        OutlinedTextField(
            value = currentTag,
            onValueChange = onTagChange,
            label = { Text("Inserisci il Tag del tuo Clan (#...)") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryNeon,
                unfocusedBorderColor = SurfaceColor,
                focusedLabelColor = PrimaryNeon,
                unfocusedLabelColor = Color.Gray,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite
            ),
            shape = RoundedCornerShape(12.dp)
        )

        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Salva Impostazioni", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}