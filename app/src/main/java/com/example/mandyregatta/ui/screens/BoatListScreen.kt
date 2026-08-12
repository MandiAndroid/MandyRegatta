package com.example.mandyregatta.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoatListScreen(
    onNavigateToPolarEdit: (String) -> Unit,
    onNavigateToRaceSetup: (String) -> Unit
) {
    val context = LocalContext.current
    val viewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(context.applicationContext as android.app.Application)
    )
    val boats by viewModel.boats.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var newBoatName by remember { mutableStateOf("") }
    var boatToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MandyRegatta - Barche") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi barca")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (boats.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Nessuna barca salvata.\nPremi + per aggiungerne una.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(boats, key = { it.id }) { boat ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = boat.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${boat.polarData.size} punti polari",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onNavigateToPolarEdit(boat.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Polari")
                                    }
                                    IconButton(onClick = { onNavigateToRaceSetup(boat.id) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Regata")
                                    }
                                    IconButton(onClick = { boatToDelete = boat.id }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Elimina",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog aggiungi barca
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Nuova barca") },
            text = {
                OutlinedTextField(
                    value = newBoatName,
                    onValueChange = { newBoatName = it },
                    label = { Text("Nome barca") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newBoatName.isNotBlank()) {
                            viewModel.addBoat(newBoatName)
                            newBoatName = ""
                            showAddDialog = false
                        }
                    }
                ) { Text("Aggiungi") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Annulla") }
            }
        )
    }

    // Dialog conferma eliminazione
    if (boatToDelete != null) {
        AlertDialog(
            onDismissRequest = { boatToDelete = null },
            title = { Text("Conferma eliminazione") },
            text = { Text("Vuoi eliminare questa barca? L'operazione non può essere annullata.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeBoat(boatToDelete!!)
                        boatToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Elimina") }
            },
            dismissButton = {
                TextButton(onClick = { boatToDelete = null }) { Text("Annulla") }
            }
        )
    }
}
