package com.example.retailflow.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.ui.theme.TransitRed
import com.example.retailflow.ui.viewmodel.CloudViewModel
import kotlinx.coroutines.delay

private const val MAX_NOTES = 500

/**
 * Tarjeta "Nube" del detalle de un turno: muestra el CRUD con el backend.
 *  - Solo en el teléfono -> "Subir a la nube" (POST)
 *  - En la nube -> se lee con GET, "Editar observación" (PUT) y "Eliminar de la nube" (DELETE)
 */
@Composable
fun CloudSyncCard(shift: HistoryEntity, viewModel: CloudViewModel) {
    val state by viewModel.detail.collectAsStateWithLifecycle()
    var showNotesDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    // Se vuelve a consultar si cambia el turno o su vínculo con la nube (tras subir o borrar)
    LaunchedEffect(shift.id, shift.remoteId) { viewModel.loadDetail(shift) }

    // Los mensajes de resultado desaparecen solos a los 4 segundos
    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(4000)
            viewModel.clearMessage()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Nube (servidor)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            val remote = state.remote
            when {
                state.isLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Conectando con el servidor...")
                }

                shift.remoteId == null -> {
                    Text("📱 Este turno solo está guardado en el teléfono.")
                    Button(onClick = { viewModel.upload(shift) }) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Subir a la nube")
                    }
                }

                else -> {
                    Text("☁️ Sincronizado con el servidor (id #${shift.remoteId})")
                    Text(
                        text = "Observación: ${remote?.notes ?: "sin observación"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Sin datos del servidor no se edita: se pisaría la observación con una vacía
                        OutlinedButton(onClick = { showNotesDialog = true }, enabled = remote != null) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Editar")
                        }
                        OutlinedButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Eliminar")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.message != null) {
                Text(
                    text = state.message.orEmpty(),
                    color = if (state.isError) TransitRed else Color(0xFF2E7D32),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    if (showNotesDialog) {
        NotesDialog(
            initial = state.remote?.notes.orEmpty(),
            onDismiss = { showNotesDialog = false },
            onSave = {
                showNotesDialog = false
                viewModel.saveNotes(shift, it)
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("¿Eliminar de la nube?") },
            text = { Text("Se borrará la copia del servidor. El turno seguirá guardado en este teléfono.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteFromCloud(shift)
                }) { Text("Eliminar", color = TransitRed) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun NotesDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Observación del turno") },
        text = {
            OutlinedTextField(
                value = text,
                // Mismo límite que el backend: así el servidor nunca responde 400 por largo
                onValueChange = { if (it.length <= MAX_NOTES) text = it },
                label = { Text("Ej: Llovió en la tarde, poco flujo") },
                supportingText = { Text("${text.length}/$MAX_NOTES") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
