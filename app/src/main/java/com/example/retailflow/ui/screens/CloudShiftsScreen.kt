package com.example.retailflow.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.retailflow.data.remote.RetrofitClient
import com.example.retailflow.data.remote.TurnoResponse
import com.example.retailflow.ui.theme.BrandBlue
import com.example.retailflow.ui.theme.TransitRed
import com.example.retailflow.ui.viewmodel.CloudListState
import com.example.retailflow.ui.viewmodel.CloudViewModel
import com.example.retailflow.util.FlowCalculations

/**
 * Turnos guardados en el backend (GET /api/turnos con Retrofit).
 * Muestra lo que hay en el servidor, no en el teléfono: sirve para comprobar la sincronización
 * y para ver turnos subidos desde otros dispositivos.
 */
@Composable
fun CloudShiftsScreen(viewModel: CloudViewModel) {
    val state by viewModel.listState.collectAsStateWithLifecycle()

    // Se consulta al entrar a la pantalla
    LaunchedEffect(Unit) { viewModel.loadCloudList() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Servidor: ${RetrofitClient.BASE_URL}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { viewModel.loadCloudList() },
                enabled = state !is CloudListState.Loading
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Actualizar")
            }
        }

        // AnimatedContent cambia con un fundido entre cargando, error y lista
        AnimatedContent(targetState = state, label = "cloudState") { current ->
            when (current) {
                is CloudListState.Loading -> CenteredBox {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Consultando el servidor...\nSi estaba dormido puede tardar cerca de un minuto.",
                        textAlign = TextAlign.Center,
                        color = Color.Gray
                    )
                }

                is CloudListState.Error -> CenteredBox {
                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = TransitRed, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(current.message, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.loadCloudList() }) { Text("Reintentar") }
                }

                is CloudListState.Success -> if (current.turnos.isEmpty()) {
                    CenteredBox {
                        Text(
                            "No hay turnos en la nube. Al cerrar un turno se sube automáticamente.",
                            textAlign = TextAlign.Center,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Text(
                                FlowCalculations.countLabel(current.turnos.size, "turno en el servidor", "turnos en el servidor"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(current.turnos, key = { it.id }) { turno -> CloudShiftCard(turno) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudShiftCard(turno: TurnoResponse) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(turno.dateLabel.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("#${turno.id}", color = Color.Gray)
            }
            Text(turno.shiftTime.orEmpty(), color = BrandBlue, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text("Flujo Total: ${FlowCalculations.countLabel(turno.totalFlow, "persona", "personas")}")
            Text("Solo Tránsito (Fuga): ${turno.transitOnlyPercentage}%", color = TransitRed)
            turno.notes?.let {
                Spacer(Modifier.height(4.dp))
                Text("📝 $it", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CenteredBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
