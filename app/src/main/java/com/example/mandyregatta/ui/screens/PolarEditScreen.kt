package com.example.mandyregatta.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mandyregatta.data.model.PolarPoint
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory

class GridCell {
    var speed by mutableStateOf("")
    var angle by mutableStateOf("")
}

class GridRow(cols: Int = 25) {
    var tws by mutableStateOf("")
    val cells = mutableStateListOf<GridCell>().apply { repeat(cols) { add(GridCell()) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolarEditScreen(
    boatId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(context.applicationContext as android.app.Application)
    )
    val boats by viewModel.boats.collectAsState()
    val boat = boats.find { it.id == boatId }

    // VARIABILI CONFIGURABILI
    var rowCount by remember { mutableIntStateOf(20) }
    var colCount by remember { mutableIntStateOf(25) }
    var tempRowCount by remember { mutableStateOf("20") }
    var tempColCount by remember { mutableStateOf("25") }

    // Griglia persistente (max 50x50) — INIZIALIZZATA SUBITO per evitare crash
    val allRows = remember {
        mutableStateListOf<GridRow>().apply {
            repeat(50) { add(GridRow(50)) }
        }
    }

    // Dialog stati
    var showExitConfirm by remember { mutableStateOf(false) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }
    var pendingImportContent by remember { mutableStateOf<String?>(null) }

    // Carica dati esistenti
    LaunchedEffect(boat) {
        boat?.let { b ->
            allRows.forEach { row ->
                row.tws = ""
                row.cells.forEach { cell ->
                    cell.speed = ""
                    cell.angle = ""
                }
            }
            val grouped = b.polarData.groupBy { it.tws }
            val sortedTws = grouped.keys.sorted()
            sortedTws.take(50).forEachIndexed { rowIndex, tws ->
                if (rowIndex < allRows.size) {
                    allRows[rowIndex].tws = tws.toString()
                    val points = grouped[tws]?.sortedBy { it.twa } ?: emptyList()
                    points.take(50).forEachIndexed { colIndex, point ->
                        if (colIndex < allRows[rowIndex].cells.size) {
                            allRows[rowIndex].cells[colIndex].speed = point.speed.toString()
                            allRows[rowIndex].cells[colIndex].angle = point.twa.toString()
                        }
                    }
                }
            }
        }
    }

    fun extractPoints(): List<PolarPoint> {
        val points = mutableListOf<PolarPoint>()
        allRows.take(rowCount).forEach { row ->
            val tws = row.tws.replace(',', '.').toDoubleOrNull()
            if (tws != null) {
                row.cells.take(colCount).forEach { cell ->
                    val speed = cell.speed.replace(',', '.').toDoubleOrNull()
                    val angle = cell.angle.replace(',', '.').toDoubleOrNull()
                    if (speed != null && angle != null) {
                        points.add(PolarPoint(tws, angle, speed))
                    }
                }
            }
        }
        return points.sortedWith(compareBy({ it.tws }, { it.twa }))
    }

    fun hasUnsavedChanges(): Boolean {
        val current = extractPoints()
        val saved = boat?.polarData?.sortedWith(compareBy({ it.tws }, { it.twa })) ?: emptyList()
        if (current.size != saved.size) return true
        return current.zip(saved).any { (c, s) ->
            c.tws != s.tws || c.twa != s.twa || c.speed != s.speed
        }
    }

    fun applyImport(content: String) {
        val points = parsePolarCsv(content)
        allRows.forEach { row ->
            row.tws = ""
            row.cells.forEach { cell ->
                cell.speed = ""
                cell.angle = ""
            }
        }
        val grouped = points.groupBy { it.tws }
        val sortedTws = grouped.keys.sorted()
        sortedTws.take(50).forEachIndexed { rowIndex, tws ->
            if (rowIndex < allRows.size) {
                allRows[rowIndex].tws = tws.toString()
                val pts = grouped[tws]?.sortedBy { it.twa } ?: emptyList()
                pts.take(50).forEachIndexed { colIndex, point ->
                    if (colIndex < allRows[rowIndex].cells.size) {
                        allRows[rowIndex].cells[colIndex].speed = point.speed.toString()
                        allRows[rowIndex].cells[colIndex].angle = point.twa.toString()
                    }
                }
            }
        }
    }

    fun handleBack() {
        if (hasUnsavedChanges()) {
            showExitConfirm = true
        } else {
            onBack()
        }
    }

    BackHandler { handleBack() }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val content = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
            if (content != null) {
                if (boat?.polarData?.isNotEmpty() == true) {
                    pendingImportContent = content
                    showOverwriteConfirm = true
                } else {
                    applyImport(content)
                }
            }
        }
    }

    fun saveGrid() {
        val points = extractPoints()
        boat?.let { b ->
            viewModel.updateBoat(b.copy(polarData = points))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Polari - ${boat?.name ?: ""}") },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    IconButton(onClick = { filePicker.launch("*/*") }) {
                        Icon(Icons.Default.Upload, contentDescription = "Importa CSV")
                    }
                    IconButton(onClick = { saveGrid() }) {
                        Icon(Icons.Default.Save, contentDescription = "Salva")
                    }
                }
            )
        }
    ) { padding ->
        val hScroll = rememberScrollState()
        val vScroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(8.dp)
        ) {
            // CONFIGURAZIONE GRIGLIA
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Dimensioni griglia", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = tempRowCount,
                            onValueChange = { tempRowCount = it },
                            label = { Text("Righe TWS") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tempColCount,
                            onValueChange = { tempColCount = it },
                            label = { Text("Coppie v/a") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val newRows = tempRowCount.toIntOrNull()?.coerceIn(1, 50) ?: 20
                                val newCols = tempColCount.toIntOrNull()?.coerceIn(1, 50) ?: 25
                                rowCount = newRows
                                colCount = newCols
                            }
                        ) { Text("Applica") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "TWS = velocità vento reale (kn) | v = velocità barca (kn) | a = angolo al vento (°)",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll)
                    .verticalScroll(vScroll)
            ) {
                Column {
                    // Header
                    Row(
                        modifier = Modifier.height(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "TWS",
                            modifier = Modifier.width(55.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall
                        )
                        repeat(colCount) { i ->
                            Text(
                                "v${i + 1}",
                                modifier = Modifier.width(62.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                "a${i + 1}",
                                modifier = Modifier.width(62.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    HorizontalDivider()

                    // Righe dati
                    repeat(rowCount) { rowIndex ->
                        val row = allRows[rowIndex]
                        Row(
                            modifier = Modifier.height(44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(55.dp)
                                    .fillMaxHeight()
                                    .border(0.5.dp, MaterialTheme.colorScheme.outline)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicTextField(
                                    value = row.tws,
                                    onValueChange = { row.tws = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Next
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            repeat(colCount) { colIndex ->
                                val cell = row.cells[colIndex]
                                Box(
                                    modifier = Modifier
                                        .width(62.dp)
                                        .fillMaxHeight()
                                        .border(0.5.dp, MaterialTheme.colorScheme.outline)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    BasicTextField(
                                        value = cell.speed,
                                        onValueChange = { cell.speed = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = ImeAction.Next
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(62.dp)
                                        .fillMaxHeight()
                                        .border(0.5.dp, MaterialTheme.colorScheme.outline)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    BasicTextField(
                                        value = cell.angle,
                                        onValueChange = { cell.angle = it },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = if (colIndex == colCount - 1) ImeAction.Done else ImeAction.Next
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    // Dialog: uscita senza salvare
    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Modifiche non salvate") },
            text = { Text("Hai fatto modifiche che non hai salvato. Vuoi uscire senza salvare?") },
            confirmButton = {
                TextButton(onClick = { showExitConfirm = false; onBack() }) {
                    Text("Esci senza salvare")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Annulla")
                }
            }
        )
    }

    // Dialog: sovrascrittura importazione
    if (showOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirm = false; pendingImportContent = null },
            title = { Text("Sovrascrivi polari?") },
            text = { Text("Esistono già ${boat?.polarData?.size ?: 0} punti polari. Vuoi sostituirli con quelli del file?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportContent?.let { applyImport(it) }
                    showOverwriteConfirm = false
                    pendingImportContent = null
                }) { Text("Sostituisci") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showOverwriteConfirm = false
                    pendingImportContent = null
                }) { Text("Annulla") }
            }
        )
    }
}

fun parsePolarCsv(content: String): List<PolarPoint> {
    val points = mutableListOf<PolarPoint>()
    val lines = content.lines().filter { it.isNotBlank() }
    if (lines.isEmpty()) return emptyList()

    val header = lines.first().split("\t").map { it.trim().replace(",", ".") }
    val twsHeaders = header.drop(1).mapNotNull { it.toDoubleOrNull() }

    for (i in 1 until lines.size) {
        val cols = lines[i].split("\t").map { it.trim().replace(",", ".") }
        if (cols.isEmpty()) continue
        val twa = cols.first().toDoubleOrNull() ?: continue
        val speeds = cols.drop(1)

        for (j in speeds.indices) {
            if (j >= twsHeaders.size) break
            val speed = speeds[j].toDoubleOrNull()
            if (speed != null) {
                points.add(PolarPoint(tws = twsHeaders[j], twa = twa, speed = speed))
            }
        }
    }
    return points
}