package com.example.retailflow.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.retailflow.ui.viewmodel.WeatherState
import com.example.retailflow.ui.viewmodel.WeatherViewModel

/**
 * Clima actual en Santiago desde la API externa Open-Meteo.
 * Sirve de contexto para el supervisor: la lluvia o el calor cambian el flujo de personas.
 */
@Composable
fun WeatherCard(viewModel: WeatherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Clima en Santiago", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = { viewModel.refresh() }, enabled = state !is WeatherState.Loading) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar clima")
                }
            }

            AnimatedContent(targetState = state, label = "weatherState") { current ->
                when (current) {
                    is WeatherState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Consultando el clima...")
                    }

                    is WeatherState.Error -> Text(current.message, color = MaterialTheme.colorScheme.error)

                    is WeatherState.Success -> {
                        val w = current.weather
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(w.emoji, fontSize = 40.sp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("${w.temperature}°C · ${w.description}", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Sensación ${w.feelsLike}°C · Humedad ${w.humidity}% · Viento ${w.windSpeed} km/h",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Fuente: Open-Meteo · actualizado ${w.updatedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
