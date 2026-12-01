package com.example.retailflow.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.retailflow.domain.ShiftEditForm
import com.example.retailflow.ui.theme.TransitRed
import com.example.retailflow.ui.viewmodel.EditShiftViewModel

/**
 * Formulario para editar un turno ya cerrado (UPDATE del historial).
 * Los errores se muestran en vivo y "Guardar cambios" solo se habilita con todo válido.
 */
@Composable
fun EditShiftScreen(
    shiftId: Int,
    viewModel: EditShiftViewModel,
    onDone: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(shiftId) { viewModel.load(shiftId) }

    // Guardado: se avisa el resultado (también si la nube falló) y se vuelve al detalle
    LaunchedEffect(state.saved) {
        if (state.saved) {
            Toast.makeText(context, state.resultMessage, Toast.LENGTH_LONG).show()
            viewModel.onSavedHandled()
            onDone()
        }
    }

    val form = state.form
    if (state.isLoading || form == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
            if (state.notFound) Text("El turno ya no existe.") else CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Corrige los datos del turno. Los totales y porcentajes se recalculan solos.",
            style = MaterialTheme.typography.bodyMedium
        )

        // 1. Fecha y horario
        SectionTitle("Fecha y horario")
        OutlinedTextField(
            value = form.date,
            onValueChange = { v -> viewModel.onChange { it.copy(date = v.take(10)) } },
            label = { Text("Fecha (dd/MM/aaaa)") },
            singleLine = true,
            isError = form.dateError != null,
            supportingText = { form.dateError?.let { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ShiftEditForm.SLOTS.forEach { slot ->
                FilterChip(
                    selected = form.slot == slot,
                    onClick = { viewModel.onChange { it.copy(slot = slot) } },
                    label = { Text(slot) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        OutlinedTextField(
            value = form.time,
            onValueChange = { v -> viewModel.onChange { it.copy(time = v.take(5)) } },
            label = { Text("Hora de cierre (HH:mm)") },
            singleLine = true,
            isError = form.timeError != null,
            supportingText = { form.timeError?.let { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )

        // 2. Personas y compradores por acceso: de aquí sale el total del turno
        SectionTitle("Personas y compradores por acceso")
        form.accesses.forEachIndexed { index, row ->
            Text(row.accessName, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Personas", row.people, form.countError(row.people), Modifier.weight(1f)) {
                    viewModel.onAccessChange(index, people = it)
                }
                NumberField("Compradores", row.buyers, form.buyersError(row), Modifier.weight(1f)) {
                    viewModel.onAccessChange(index, buyers = it)
                }
            }
        }
        Text(
            "Total del turno: ${form.totalPeople} personas · ${form.totalBuyers} compradores",
            fontWeight = FontWeight.Bold
        )
        ErrorText(form.totalError)

        // 3. Edades: deben sumar el total
        SectionTitle("Distribución por edad")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Niños", form.child, form.countError(form.child), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(child = v) } }
            NumberField("Jóvenes", form.young, form.countError(form.young), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(young = v) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Adultos", form.adult, form.countError(form.adult), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(adult = v) } }
            NumberField("Seniors", form.senior, form.countError(form.senior), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(senior = v) } }
        }
        ErrorText(form.ageSumError)

        // 4. Tipo de visita (cantidad de registros)
        SectionTitle("Modalidad de visita (registros)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Solos", form.solo, form.countError(form.solo), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(solo = v) } }
            NumberField("Parejas", form.couple, form.countError(form.couple), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(couple = v) } }
            NumberField("Grupos", form.group, form.countError(form.group), Modifier.weight(1f)) { v -> viewModel.onChange { it.copy(group = v) } }
        }
        ErrorText(form.visitsError)

        Button(
            onClick = { viewModel.save() },
            enabled = form.isValid && !state.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                Spacer(Modifier.width(12.dp))
                Text("Guardando...")
            } else {
                Text("Guardar cambios")
            }
        }
        OutlinedButton(onClick = onDone, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
            Text("Cancelar")
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ErrorText(message: String?) {
    AnimatedVisibility(visible = message != null) {
        Text(message.orEmpty(), color = TransitRed, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    error: String?,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        // Solo dígitos y máximo 5 caracteres: no se puede escribir algo que no sea un conteo
        onValueChange = { onChange(EditShiftViewModel.digits(it)) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = { error?.let { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}
