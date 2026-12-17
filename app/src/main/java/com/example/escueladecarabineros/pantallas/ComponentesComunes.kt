package com.example.escueladecarabineros.pantallas

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.datos.ErrorServidor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Pestañas con scroll horizontal: la seleccionada es Button y las demás OutlinedButton. */
@Composable
fun BarraPestanas(
    titulos: List<String>,
    seleccionada: Int,
    onSeleccion: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        titulos.forEachIndexed { i, titulo ->
            if (seleccionada == i) {
                Button(onClick = { onSeleccion(i) }) {
                    Text(titulo)
                }
            } else {
                OutlinedButton(onClick = { onSeleccion(i) }) {
                    Text(titulo)
                }
            }
        }
    }
}

/** Muestra un texto descargado dentro de la app (sirve sin internet). */
@Composable
fun VisorTexto(titulo: String, contenido: String, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton(onClick = onCerrar) {
                Text("Cerrar")
            }
        },
        title = { Text(titulo) },
        text = {
            Text(
                text = contenido,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    )
}

/** Muestra mensajes cortos (Toast) desde cualquier parte, por ejemplo cuando falla la conexión. */
object Aviso {
    private var contexto: Context? = null

    fun iniciar(context: Context) {
        contexto = context.applicationContext
    }

    fun mostrar(texto: String) {
        val c = contexto ?: return
        Toast.makeText(c, texto, Toast.LENGTH_LONG).show()
    }
}

/**
 * Como scope.launch, pero si falla la red o el servidor avisa al usuario
 * en vez de cerrar la app.
 */
fun CoroutineScope.lanzarSeguro(bloque: suspend () -> Unit): Job {
    return launch {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ErrorServidor) {
            Aviso.mostrar(e.message ?: "No se pudo completar la acción")
        } catch (e: Exception) {
            Aviso.mostrar("Ocurrió un error inesperado. Inténtalo de nuevo.")
        }
    }
}

/** Tarjeta que aparece cuando no se pudo hablar con el servidor, con botón para reintentar. */
@Composable
fun AvisoServidor(mensaje: String, onReintentar: () -> Unit) {
    if (mensaje.isNotEmpty()) {
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("No se pudo conectar con el servidor", style = MaterialTheme.typography.titleMedium)
                Text(mensaje)
                TextButton(onClick = onReintentar) {
                    Text("Reintentar")
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

/** Encabezado de los paneles: saludo, rol y botón para cerrar sesión. */
@Composable
fun EncabezadoPanel(saludo: String, rol: String, onLogout: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(saludo, style = MaterialTheme.typography.headlineSmall)
            Text(rol, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = onLogout) {
            Text("Cerrar Sesión")
        }
    }
}

/** Título de un grupo dentro de una lista (por ejemplo, una asignatura con sus consultas). */
@Composable
fun CabeceraGrupo(titulo: String, detalle: String) {
    Spacer(modifier = Modifier.height(12.dp))
    Text(titulo, style = MaterialTheme.typography.titleMedium)
    Text(detalle, style = MaterialTheme.typography.bodySmall)
    Spacer(modifier = Modifier.height(4.dp))
}

/** Botón que muestra la opción elegida y despliega la lista de opciones al tocarlo. */
@Composable
fun SelectorDesplegable(
    textoActual: String,
    opciones: List<String>,
    onElegir: (Int) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { abierto = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(textoActual, modifier = Modifier.weight(1f))
            Text("▾")
        }
        DropdownMenu(
            expanded = abierto,
            onDismissRequest = { abierto = false }
        ) {
            opciones.forEachIndexed { i, opcion ->
                DropdownMenuItem(
                    text = { Text(opcion) },
                    onClick = {
                        abierto = false
                        onElegir(i)
                    }
                )
            }
        }
    }
}
