package com.example.escueladecarabineros.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.escueladecarabineros.datos.AcademicoAcceso
import com.example.escueladecarabineros.datos.Asignatura
import com.example.escueladecarabineros.datos.Consulta
import com.example.escueladecarabineros.datos.Material
import com.example.escueladecarabineros.datos.Progreso
import com.example.escueladecarabineros.datos.Unidad
import com.example.escueladecarabineros.datos.UsuarioAcceso
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.graphics.Color
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.example.escueladecarabineros.datos.Archivos
import com.example.escueladecarabineros.datos.Descarga
import com.example.escueladecarabineros.datos.ErrorArchivo
import com.example.escueladecarabineros.datos.ErrorServidor
import com.example.escueladecarabineros.datos.AsignaturaDocente
import com.example.escueladecarabineros.datos.ROL_DOCENTE
import com.example.escueladecarabineros.datos.Usuario
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.example.escueladecarabineros.datos.Mensaje
import com.example.escueladecarabineros.datos.ROL_ESTUDIANTE
import com.example.escueladecarabineros.datos.esDescargable
import com.example.escueladecarabineros.datos.formatoTamano

fun formatoFecha(milisegundos: Long): String {
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(milisegundos))
}

@Composable
fun PantallaEstudiante(
    usuarioAcceso: UsuarioAcceso,
    academicoAcceso: AcademicoAcceso,
    usuarioId: Int,
    nombreUsuario: String,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var pestana by rememberSaveable { mutableStateOf(0) }
    var asignaturas by remember { mutableStateOf(listOf<Asignatura>()) }
    var unidades by remember { mutableStateOf(listOf<Unidad>()) }
    var materiales by remember { mutableStateOf(listOf<Material>()) }
    var revisados by remember { mutableStateOf(listOf<Int>()) }
    var consultas by remember { mutableStateOf(listOf<Consulta>()) }
    var descargas by remember { mutableStateOf(listOf<Descarga>()) }
    var errorServidor by remember { mutableStateOf("") }
    var asignaturaDocentes by remember { mutableStateOf(listOf<AsignaturaDocente>()) }
    var docentes by remember { mutableStateOf(listOf<Usuario>()) }
    // Pestañas por las que fue pasando (para volver "atrás" como en una app real). Ej: "0,2,3"
    var historial by rememberSaveable { mutableStateOf("") }
    var mensajes by remember { mutableStateOf(listOf<Mensaje>()) }
    var ultimoIngreso by remember { mutableStateOf(0L) }

    // Trae los datos desde Supabase (todas las consultas a la vez, para que sea más rápido)
    suspend fun cargar() {
        try {
            coroutineScope {
                val pAsignaturas = async { academicoAcceso.listarAsignaturas() }
                val pUnidades = async { academicoAcceso.listarUnidades() }
                val pMateriales = async { academicoAcceso.listarMateriales() }
                val pRevisados = async { academicoAcceso.listarRevisados(usuarioId) }
                val pConsultas = async { academicoAcceso.consultasDe(usuarioId) }
                val pMensajes = async { academicoAcceso.mensajesDeUsuario(usuarioId) }
                val pIngreso = async { usuarioAcceso.buscarPorId(usuarioId)?.ultimoIngreso ?: 0L }
                val pAsigDocentes = async { academicoAcceso.listarAsignaturaDocentes() }
                val pDocentes = async { usuarioAcceso.listarPorRol(ROL_DOCENTE) }
                asignaturas = pAsignaturas.await()
                unidades = pUnidades.await()
                materiales = pMateriales.await()
                revisados = pRevisados.await()
                consultas = pConsultas.await()
                mensajes = pMensajes.await()
                ultimoIngreso = pIngreso.await()
                asignaturaDocentes = pAsigDocentes.await()
                docentes = pDocentes.await()
            }
            errorServidor = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorServidor = if (e is ErrorServidor) (e.message ?: "Error de conexión") else "No se pudo cargar la información"
        }
        // Las descargas están guardadas en el teléfono: se cargan siempre, haya o no internet
        descargas = academicoAcceso.listarDescargas(usuarioId)
    }

    LaunchedEffect(Unit) { cargar() }

    // Con la pestaña Mensajes abierta, revisa si llegaron mensajes nuevos cada pocos segundos
    LaunchedEffect(pestana) {
        if (pestana == 3) {
            while (true) {
                delay(5000)
                try {
                    mensajes = academicoAcceso.mensajesDeUsuario(usuarioId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sin conexión: se vuelve a intentar en el próximo ciclo
                }
            }
        }
    }


    val materialesNuevos = materiales.filter { it.fecha > ultimoIngreso }.size
    val respuestasNuevas = consultas.filter { it.respuesta.isNotEmpty() && !it.respuestaVista }.size
    val mensajesNuevos = mensajes.count { it.emisorId != usuarioId && !it.leido }
    val enLinea by rememberEnLinea()

    // Cada pestaña guarda su propio estado y su posición de scroll
    val holder = rememberSaveableStateHolder()

    // Ir a otra pestaña recordando de dónde vienes
    fun irA(nueva: Int) {
        if (nueva != pestana) {
            historial = if (historial.isEmpty()) "$pestana" else "$historial,$pestana"
            pestana = nueva
        }
    }

    // "Atrás" vuelve a la pestaña anterior, como en una app real. Solo sale de la app cuando no queda historial
    BackHandler(enabled = historial.isNotEmpty()) {
        val partes = historial.split(",")
        pestana = partes.last().toInt()
        historial = partes.dropLast(1).joinToString(",")
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFD7EBD9)) {
        // safeDrawingPadding: deja el contenido fuera de la barra de estado, la barra de navegación y el teclado
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {

            EncabezadoPanel(
                saludo = "Hola, $nombreUsuario",
                rol = "Panel Estudiante",
                onLogout = onLogout
            )

            Spacer(modifier = Modifier.height(12.dp))


            BarraPestanas(
                titulos = listOf(
                    "Materias",
                    "Progreso",
                    "Consultas",
                    "Mensajes ($mensajesNuevos)",
                    "Descargas (${descargas.size})"
                ),
                seleccionada = pestana,
                onSeleccion = { irA(it) }
            )

            Spacer(modifier = Modifier.height(12.dp))


            // Cada pestaña tiene su propio scroll: al volver "atrás" queda justo donde estaba
            Box(modifier = Modifier.weight(1f)) {
            holder.SaveableStateProvider(pestana) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {


                if (enLinea) {
                    AvisoServidor(
                        mensaje = errorServidor,
                        onReintentar = { scope.lanzarSeguro { cargar() } }
                    )
                }

                if (!enLinea) {
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Sin conexión a internet", style = MaterialTheme.typography.titleMedium)
                            Text("Puedes revisar el material que ya descargaste.")
                            if (pestana != 4) {
                                TextButton(onClick = { irA(4) }) {
                                    Text("Ir a Descargas")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (mensajesNuevos > 0 && pestana != 3) {
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Tienes $mensajesNuevos mensaje(s) sin leer.")
                            TextButton(onClick = { irA(3) }) {
                                Text("Ver mensajes")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (materialesNuevos > 0 || respuestasNuevas > 0) {
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Avisos", style = MaterialTheme.typography.titleMedium)
                            if (materialesNuevos > 0) {
                                Text("Se publicaron $materialesNuevos material(es) nuevo(s).")
                            }
                            if (respuestasNuevas > 0) {
                                Text("El docente respondió $respuestasNuevas consulta(s).")
                            }
                            TextButton(onClick = {
                                scope.lanzarSeguro {
                                    usuarioAcceso.actualizarUltimoIngreso(usuarioId, System.currentTimeMillis())
                                    academicoAcceso.marcarRespuestasVistas(usuarioId)
                                    cargar()
                                }
                            }) {
                                Text("Entendido")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                when (pestana) {
                    0 -> TabMaterias(
                        asignaturas = asignaturas,
                        unidades = unidades,
                        materiales = materiales,
                        revisados = revisados,
                        academicoAcceso = academicoAcceso,
                        usuarioId = usuarioId,
                        nombreUsuario = nombreUsuario,
                        descargas = descargas,
                        asignaturaDocentes = asignaturaDocentes,
                        docentes = docentes,
                        onActualizar = { scope.lanzarSeguro { cargar() } },
                        onConsultaEnviada = {
                            scope.lanzarSeguro { cargar() }
                            irA(2)
                        }
                    )
                    1 -> TabProgreso(
                        asignaturas = asignaturas,
                        unidades = unidades,
                        materiales = materiales,
                        revisados = revisados
                    )
                    2 -> TabConsultas(consultas = consultas, asignaturas = asignaturas, docentes = docentes)
                    3 -> TabMensajes(
                        usuarioId = usuarioId,
                        nombreUsuario = nombreUsuario,
                        rol = ROL_ESTUDIANTE,
                        usuarioAcceso = usuarioAcceso,
                        academicoAcceso = academicoAcceso,
                        mensajes = mensajes,
                        onActualizar = { scope.lanzarSeguro { cargar() } }
                    )
                    else -> TabDescargas(
                        descargas = descargas,
                        academicoAcceso = academicoAcceso,
                        usuarioId = usuarioId,
                        onActualizar = { scope.lanzarSeguro { cargar() } }
                    )
                }
            }
            }
            }
        }
    }
}

private fun materialesDeAsignatura(
    asignaturaId: Int,
    unidades: List<Unidad>,
    materiales: List<Material>
): List<Material> {
    val idsUnidades = unidades.filter { it.asignaturaId == asignaturaId }.map { it.id }
    return materiales.filter { idsUnidades.contains(it.unidadId) }
}
@Composable
private fun TabMaterias(
    asignaturas: List<Asignatura>,
    unidades: List<Unidad>,
    materiales: List<Material>,
    revisados: List<Int>,
    descargas: List<Descarga>,
    asignaturaDocentes: List<AsignaturaDocente>,
    docentes: List<Usuario>,
    academicoAcceso: AcademicoAcceso,
    usuarioId: Int,
    nombreUsuario: String,
    onActualizar: () -> Unit,
    onConsultaEnviada: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var asignaturaSel by rememberSaveable { mutableStateOf(0) } // 0 = ninguna seleccionada
    var materialConsulta by remember { mutableStateOf<Material?>(null) }
    var asuntoConsulta by remember { mutableStateOf("") }
    var contenidoConsulta by remember { mutableStateOf("") }
    var docenteElegido by remember { mutableStateOf(0) } // solo se usa si la asignatura tiene varios docentes

    val materialActual = materialConsulta
    val asignaturaActual = asignaturas.find { it.id == asignaturaSel }

    // Descarga de material para verlo sin conexión
    val context = LocalContext.current
    var descargando by remember { mutableStateOf(0) } // id del material que se está descargando
    var avisoDescarga by remember { mutableStateOf("") }
    var textoVisor by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Deja el mensaje en pantalla y además lo muestra como Toast (así se ve aunque la lista esté más abajo)
    fun avisar(texto: String) {
        avisoDescarga = texto
        if (texto.isNotEmpty()) {
            Toast.makeText(context, texto, Toast.LENGTH_LONG).show()
        }
    }

    fun descargarMaterial(m: Material) {
        scope.lanzarSeguro {
            descargando = m.id
            avisoDescarga = ""
            try {
                val nueva = Archivos.descargar(context, m, usuarioId)
                academicoAcceso.eliminarDescarga(usuarioId, m.id)
                academicoAcceso.insertarDescarga(nueva)
                avisar("Listo: \"${m.titulo}\" ya está disponible sin conexión.")
                onActualizar()
            } catch (e: ErrorArchivo) {
                avisar(e.message ?: "No se pudo descargar el material")
            } catch (e: Exception) {
                avisar("No se pudo descargar el material")
            }
            descargando = 0
        }
    }

    fun quitarDescarga(d: Descarga) {
        scope.lanzarSeguro {
            Archivos.borrarArchivo(d.ruta)
            academicoAcceso.eliminarDescarga(usuarioId, d.materialId)
            avisoDescarga = ""
            onActualizar()
        }
    }

    // "Atrás" cierra el formulario de consulta o vuelve a la lista de asignaturas
    BackHandler(enabled = materialConsulta != null || asignaturaSel != 0) {
        if (materialConsulta != null) {
            asuntoConsulta = ""
            contenidoConsulta = ""
            materialConsulta = null
        } else {
            asignaturaSel = 0
        }
    }

    val visor = textoVisor
    if (visor != null) {
        VisorTexto(titulo = visor.first, contenido = visor.second, onCerrar = { textoVisor = null })
    }

    if (materialActual != null) {

        Text("Consulta al docente", style = MaterialTheme.typography.titleMedium)
        Text("Sobre: ${materialActual.titulo}", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(8.dp))

        // La consulta va dirigida al docente que dicta esta asignatura
        val unidadForm = unidades.find { it.id == materialActual.unidadId }
        val asignaturaForm = asignaturas.find { it.id == unidadForm?.asignaturaId }
        val docentesDeAsignatura = asignaturaDocentes
            .filter { it.asignaturaId == asignaturaForm?.id }
            .mapNotNull { ad -> docentes.find { it.id == ad.docenteId } }
        val docenteDestino = docentesDeAsignatura.find { it.id == docenteElegido }
            ?: docentesDeAsignatura.firstOrNull()

        if (docenteDestino == null) {
            Text(
                "Esta asignatura aún no tiene un docente asignado. Cuando un docente la tome podrás enviarle consultas.",
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
        } else if (docentesDeAsignatura.size == 1) {
            Text("Para: ${docenteDestino.nombre}", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Text("Enviar a:", style = MaterialTheme.typography.bodyLarge)
            SelectorDesplegable(
                textoActual = docenteDestino.nombre,
                opciones = docentesDeAsignatura.map { it.nombre },
                onElegir = { i -> docenteElegido = docentesDeAsignatura[i].id }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = asuntoConsulta,
            onValueChange = { asuntoConsulta = it },
            label = { Text("Asunto") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = contenidoConsulta,
            onValueChange = { contenidoConsulta = it },
            label = { Text("Escribe tu duda") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (docenteDestino != null && asuntoConsulta.isNotBlank() && contenidoConsulta.isNotBlank()) {
                    val unidad = unidades.find { it.id == materialActual.unidadId }
                    val asig = asignaturas.find { it.id == unidad?.asignaturaId }
                    scope.lanzarSeguro {
                        academicoAcceso.insertarConsulta(
                            Consulta(
                                asignaturaId = asig?.id ?: 0,
                                unidadId = unidad?.id ?: 0,
                                materialId = materialActual.id,
                                materialTitulo = materialActual.titulo,
                                contexto = "${asig?.codigo ?: ""} · Unidad ${unidad?.numero ?: 0}",
                                emisorId = usuarioId,
                                emisorNombre = nombreUsuario,
                                docenteId = docenteDestino.id,
                                asunto = asuntoConsulta.trim(),
                                contenido = contenidoConsulta.trim()
                            )
                        )
                        asuntoConsulta = ""
                        contenidoConsulta = ""
                        materialConsulta = null
                        onConsultaEnviada()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enviar consulta")
        }
        OutlinedButton(
            onClick = {
                asuntoConsulta = ""
                contenidoConsulta = ""
                materialConsulta = null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cancelar")
        }

    } else if (asignaturaActual == null) {

        Text("Mis asignaturas", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))

        asignaturas.forEach { a ->
            val mats = materialesDeAsignatura(a.id, unidades, materiales)
            val hechos = mats.filter { revisados.contains(it.id) }.size
            val fraccion = if (mats.isEmpty()) 0f else hechos.toFloat() / mats.size

            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(a.nombre, style = MaterialTheme.typography.bodyLarge)
                    Text("Código: ${a.codigo}", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { fraccion },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Text("$hechos de ${mats.size} materiales estudiados", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { asignaturaSel = a.id }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ver unidades")
                    }
                }
            }
        }

    } else {

        OutlinedButton(onClick = { asignaturaSel = 0 }, modifier = Modifier.fillMaxWidth()) {
            Text("Volver a asignaturas")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(asignaturaActual.nombre, style = MaterialTheme.typography.titleMedium)
        Text("Código: ${asignaturaActual.codigo}", style = MaterialTheme.typography.bodySmall)
        if (avisoDescarga.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(avisoDescarga, color = MaterialTheme.colorScheme.primary)
        }

        unidades.filter { it.asignaturaId == asignaturaActual.id }.forEach { u ->
            val mats = materiales.filter { it.unidadId == u.id }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Unidad ${u.numero}: ${u.nombre}", style = MaterialTheme.typography.titleSmall)

            if (mats.isEmpty()) {
                Text("Sin materiales publicados aún.", style = MaterialTheme.typography.bodySmall)
            }

            mats.forEach { m ->
                val estudiado = revisados.contains(m.id)

                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(m.titulo, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Tipo: ${m.tipo} · ${formatoFecha(m.fecha)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (m.enlace.isNotBlank()) {
                            Text("Enlace: ${m.enlace}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            if (estudiado) "Estado: Revisado" else "Estado: Pendiente",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    scope.lanzarSeguro {
                                        if (estudiado) {
                                            academicoAcceso.desmarcarEstudiado(usuarioId, m.id)
                                        } else {
                                            academicoAcceso.marcarEstudiado(
                                                Progreso(usuarioId = usuarioId, materialId = m.id)
                                            )
                                        }
                                        onActualizar()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (estudiado) "Desmarcar" else "Marcar estudiado")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { materialConsulta = m },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Consultar")
                            }
                        }

                        // ---- Descarga para uso sin conexión ----
                        if (m.esDescargable()) {
                            val descarga = descargas.find { it.materialId == m.id }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (descarga != null) {
                                Text(
                                    "Disponible sin conexión (${formatoTamano(descarga.tamano)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            avisar(
                                                Archivos.abrir(context, descarga) { titulo, texto ->
                                                    textoVisor = Pair(titulo, texto)
                                                }
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Abrir")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { quitarDescarga(descarga) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Quitar descarga")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { descargarMaterial(m) },
                                    enabled = descargando == 0,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (descargando == m.id) "Descargando..." else "Descargar para ver sin conexión")
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Este material no tiene archivo descargable.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabProgreso(
    asignaturas: List<Asignatura>,
    unidades: List<Unidad>,
    materiales: List<Material>,
    revisados: List<Int>
) {
    val total = materiales.size
    val hechos = materiales.filter { revisados.contains(it.id) }.size
    val fraccion = if (total == 0) 0f else hechos.toFloat() / total

    Text("Tablero de autoaprendizaje", style = MaterialTheme.typography.titleMedium)
    Spacer(modifier = Modifier.height(8.dp))

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Avance general: ${(fraccion * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { fraccion },
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )
            Text("$hechos de $total materiales estudiados", style = MaterialTheme.typography.bodySmall)
        }
    }

    asignaturas.forEach { a ->
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(a.nombre, style = MaterialTheme.typography.bodyLarge)

                unidades.filter { it.asignaturaId == a.id }.forEach { u ->
                    val mats = materiales.filter { it.unidadId == u.id }
                    val hechosUnidad = mats.filter { revisados.contains(it.id) }.size
                    val fraccionUnidad = if (mats.isEmpty()) 0f else hechosUnidad.toFloat() / mats.size

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Unidad ${u.numero}: ${u.nombre} ($hechosUnidad/${mats.size})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    LinearProgressIndicator(
                        progress = { fraccionUnidad },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabConsultas(
    consultas: List<Consulta>,
    asignaturas: List<Asignatura>,
    docentes: List<Usuario>
) {
    Text("Mis consultas", style = MaterialTheme.typography.titleMedium)
    Text(
        "Ordenadas por asignatura. Cada una la responde el docente que dicta esa asignatura.",
        style = MaterialTheme.typography.bodySmall
    )

    if (consultas.isEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Aún no has enviado consultas. Puedes hacerlo con el botón Consultar de cada material.",
            style = MaterialTheme.typography.bodySmall
        )
    }

    asignaturas.forEach { a ->
        val deAsignatura = consultas.filter { it.asignaturaId == a.id }
        if (deAsignatura.isNotEmpty()) {
            val pendientes = deAsignatura.count { it.respuesta.isEmpty() }
            CabeceraGrupo(
                titulo = "${a.codigo} · ${a.nombre}",
                detalle = "${deAsignatura.size} consulta(s), $pendientes pendiente(s)"
            )
            deAsignatura.forEach { c -> TarjetaConsultaEstudiante(consulta = c, docentes = docentes) }
        }
    }

    // Consultas antiguas, de una asignatura que ya no existe
    val sinAsignatura = consultas.filter { c -> asignaturas.none { it.id == c.asignaturaId } }
    if (sinAsignatura.isNotEmpty()) {
        CabeceraGrupo(titulo = "Otras consultas", detalle = "${sinAsignatura.size} consulta(s)")
        sinAsignatura.forEach { c -> TarjetaConsultaEstudiante(consulta = c, docentes = docentes) }
    }
}

@Composable
private fun TarjetaConsultaEstudiante(consulta: Consulta, docentes: List<Usuario>) {
    val docente = docentes.find { it.id == consulta.docenteId }?.nombre ?: "Sin docente"

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(consulta.asunto, style = MaterialTheme.typography.bodyLarge)
            Text("Para: $docente", style = MaterialTheme.typography.bodySmall)
            Text("${consulta.contexto} · ${consulta.materialTitulo}", style = MaterialTheme.typography.bodySmall)
            Text(formatoFecha(consulta.fecha), style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(consulta.contenido)
            Spacer(modifier = Modifier.height(8.dp))

            if (consulta.respuesta.isEmpty()) {
                Text("Estado: Pendiente de respuesta", color = MaterialTheme.colorScheme.error)
            } else {
                Text(
                    "Respondida el ${formatoFecha(consulta.fechaRespuesta)}",
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Respuesta de $docente: ${consulta.respuesta}")
            }
        }
    }
}

@Composable
private fun TabDescargas(
    descargas: List<Descarga>,
    academicoAcceso: AcademicoAcceso,
    usuarioId: Int,
    onActualizar: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var aviso by remember { mutableStateOf("") }
    var textoVisor by remember { mutableStateOf<Pair<String, String>?>(null) }

    val visor = textoVisor
    if (visor != null) {
        VisorTexto(titulo = visor.first, contenido = visor.second, onCerrar = { textoVisor = null })
    }

    Text("Material descargado", style = MaterialTheme.typography.titleMedium)
    Text("Estos archivos se pueden revisar sin conexión a internet.", style = MaterialTheme.typography.bodySmall)
    Spacer(modifier = Modifier.height(8.dp))

    if (descargas.isEmpty()) {
        Text(
            "Aún no has descargado material. Entra a Materias y usa el botón Descargar.",
            style = MaterialTheme.typography.bodySmall
        )
    }

    descargas.forEach { d ->
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(d.materialTitulo, style = MaterialTheme.typography.bodyLarge)
                Text("${d.nombreArchivo} · ${formatoTamano(d.tamano)}", style = MaterialTheme.typography.bodySmall)
                Text("Descargado el ${formatoFecha(d.fecha)}", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            aviso = Archivos.abrir(context, d) { titulo, texto ->
                                textoVisor = Pair(titulo, texto)
                            }
                            if (aviso.isNotEmpty()) {
                                Toast.makeText(context, aviso, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Abrir")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.lanzarSeguro {
                                Archivos.borrarArchivo(d.ruta)
                                academicoAcceso.eliminarDescarga(usuarioId, d.materialId)
                                aviso = ""
                                onActualizar()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Eliminar")
                    }
                }
            }
        }
    }

    if (aviso.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(aviso, color = MaterialTheme.colorScheme.error)
    }
}
