package com.example.inventary.ui.inventory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLoteScreen(
    viewModel: InventoryViewModel,
    loteId: Long,
    onNavigateBack: () -> Unit
) {
    val lotes by viewModel.lotesConProducto.collectAsStateWithLifecycle()
    val loteConProducto = lotes.find { it.lote.id_lote == loteId }

    var cantidad by remember { mutableStateOf(loteConProducto?.lote?.cantidad_actual?.toString() ?: "") }
    var costoUnitario by remember { mutableStateOf(loteConProducto?.lote?.costo_unitario?.toString() ?: "") }
    var motivo by remember { mutableStateOf(loteConProducto?.lote?.motivo_ingreso ?: "") }

    LaunchedEffect(loteConProducto) {
        if (loteConProducto != null && cantidad.isEmpty()) {
            cantidad = loteConProducto.lote.cantidad_actual.toString()
            costoUnitario = loteConProducto.lote.costo_unitario.toString()
            motivo = loteConProducto.lote.motivo_ingreso
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar Lote") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = loteConProducto?.producto_nombre ?: "",
                onValueChange = {},
                label = { Text("Producto") },
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = false
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = cantidad,
                onValueChange = { cantidad = it },
                label = { Text("Cantidad Actual") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = costoUnitario,
                onValueChange = { costoUnitario = it },
                label = { Text("Costo Unitario ($)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = motivo,
                onValueChange = { motivo = it },
                label = { Text("Motivo") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {
                    val qty = cantidad.toIntOrNull() ?: 0
                    val cost = costoUnitario.toDoubleOrNull() ?: 0.0
                    viewModel.updateLote(
                        idLote = loteId,
                        cantidadActual = qty,
                        costoUnitario = cost,
                        fechaVencimiento = loteConProducto?.lote?.fecha_vencimiento,
                        motivo = motivo,
                        onSuccess = onNavigateBack
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = cantidad.isNotBlank() && costoUnitario.isNotBlank()
            ) {
                Text("Actualizar Lote", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
