package com.example.mandyregatta.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BoatListScreen(
    onNavigateToPolarEdit: (String) -> Unit,
    onNavigateToDirectRace: (String) -> Unit,
    onNavigateToRouting: (String) -> Unit
) {
    val context = LocalContext.current

    val viewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(
            context.applicationContext as android.app.Application
        )
    )

    val boats by viewModel.boats.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var newBoatName by remember { mutableStateOf("") }
    var boatToDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("MandyRegatta - Barche")
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    showAddDialog = true
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aggiungi barca"
                )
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
                        text = "Nessuna barca salvata.\nPremi + per aggiungerne una.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = boats,
                        key = { it.id }
                    ) { boat ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = boat.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Spacer(
                                        modifier = Modifier.size(2.dp)
                                    )

                                    Text(
                                        text = "${boat.polarData.size} punti polari",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            onNavigateToPolarEdit(boat.id)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Modifica polari"
                                        )
                                    }

                                    /*
                                     * Play verde: apre direttamente la nuova pagina
                                     * della procedura di partenza.
                                     */
                                    IconButton(
                                        onClick = {
                                            onNavigateToDirectRace(boat.id)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Procedura di partenza diretta",
                                            tint = Color(0xFF00C853)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onNavigateToRouting(boat.id)
                                        }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Public,
                                                contentDescription = "Routing regata lunga",
                                                tint = Color(0xFF2979FF)
                                            )
                                            Text(
                                                text = "⛵",
                                                fontSize = 10.sp,
                                                modifier = Modifier.offset(x = 6.dp, y = 6.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            boatToDelete = boat.id
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Elimina barca",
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

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
            },
            title = {
                Text("Nuova barca")
            },
            text = {
                OutlinedTextField(
                    value = newBoatName,
                    onValueChange = {
                        newBoatName = it
                    },
                    label = {
                        Text("Nome barca")
                    },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newBoatName.isNotBlank()) {
                            viewModel.addBoat(newBoatName.trim())
                            newBoatName = ""
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Aggiungi")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                    }
                ) {
                    Text("Annulla")
                }
            }
        )
    }

    if (boatToDelete != null) {
        AlertDialog(
            onDismissRequest = {
                boatToDelete = null
            },
            title = {
                Text("Conferma eliminazione")
            },
            text = {
                Text(
                    "Vuoi eliminare questa barca? " +
                            "L'operazione non può essere annullata."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeBoat(boatToDelete!!)
                        boatToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        boatToDelete = null
                    }
                ) {
                    Text("Annulla")
                }
            }
        )
    }
}