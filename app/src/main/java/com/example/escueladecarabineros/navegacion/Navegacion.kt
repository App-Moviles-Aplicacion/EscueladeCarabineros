package com.example.escueladecarabineros.navegacion

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.escueladecarabineros.datos.AcademicoAcceso
import com.example.escueladecarabineros.datos.ErrorServidor
import com.example.escueladecarabineros.datos.ROL_DOCENTE
import com.example.escueladecarabineros.datos.ROL_ESTUDIANTE
import com.example.escueladecarabineros.datos.SesionManager
import com.example.escueladecarabineros.datos.UsuarioAcceso
import kotlinx.coroutines.CancellationException
import com.example.escueladecarabineros.pantallas.*

object Rutas {
    const val LOGIN = "login"
    const val REGISTRO = "register"
    const val ESTUDIANTE = "home_estudiante"
    const val DOCENTE = "home_docente"
}

private fun rutaDeInicio(rol: String): String {
    return if (rol == ROL_DOCENTE) Rutas.DOCENTE else Rutas.ESTUDIANTE
}

@Composable
fun Navegacion(
    usuarioAcceso: UsuarioAcceso,
    academicoAcceso: AcademicoAcceso,
    sesion: SesionManager
) {
    val navController = rememberNavController()

    var usuarioId by remember { mutableStateOf(sesion.usuarioId) }
    var usuarioNombre by remember { mutableStateOf(sesion.nombre) }
    var usuarioRol by remember { mutableStateOf(sesion.rol) }
    var rutaInicial by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        var destino = Rutas.LOGIN
        if (sesion.hayUsuario()) {
            var valida = true
            try {
                val usuario = usuarioAcceso.buscarPorId(sesion.usuarioId)
                if (usuario == null || usuario.rol != sesion.rol) valida = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: ErrorServidor) {
                if (e.noAutorizado) valida = false
            } catch (e: Exception) {
            }

            if (valida) {
                destino = rutaDeInicio(sesion.rol)
            } else {
                sesion.cerrar()
                usuarioId = 0
                usuarioNombre = ""
                usuarioRol = ""
            }
        }
        rutaInicial = destino
    }

    fun irALogin() {
        navController.navigate(Rutas.LOGIN) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun cerrarSesion() {
        sesion.cerrar()
        usuarioId = 0
        usuarioNombre = ""
        usuarioRol = ""
        irALogin()
    }

    val inicio = rutaInicial
    if (inicio == null) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFD7EBD9)) {}
    } else {
        NavHost(navController = navController, startDestination = inicio) {

            composable(Rutas.LOGIN) {
                PantallaLogin(
                    usuarioAcceso = usuarioAcceso,
                    onLoginSuccess = { usuario ->
                        sesion.iniciar(usuario)
                        usuarioId = usuario.id
                        usuarioNombre = usuario.nombre
                        usuarioRol = usuario.rol
                        navController.navigate(rutaDeInicio(usuario.rol)) {
                            popUpTo(Rutas.LOGIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onNavigateToRegister = {
                        navController.navigate(Rutas.REGISTRO) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Rutas.REGISTRO) {
                PantallaRegistro(
                    usuarioAcceso = usuarioAcceso,
                    onRegisterSuccess = { navController.popBackStack() },
                    onVolver = { navController.popBackStack() }
                )
            }

            composable(Rutas.ESTUDIANTE) {
                val autorizado = remember { usuarioId != 0 && usuarioRol == ROL_ESTUDIANTE }
                val idActual = remember { usuarioId }
                val nombreActual = remember { usuarioNombre }

                if (autorizado) {
                    PantallaEstudiante(
                        usuarioAcceso = usuarioAcceso,
                        academicoAcceso = academicoAcceso,
                        usuarioId = idActual,
                        nombreUsuario = nombreActual,
                        onLogout = { cerrarSesion() }
                    )
                } else {
                    LaunchedEffect(Unit) { cerrarSesion() }
                }
            }

            composable(Rutas.DOCENTE) {
                val autorizado = remember { usuarioId != 0 && usuarioRol == ROL_DOCENTE }
                val idActual = remember { usuarioId }
                val nombreActual = remember { usuarioNombre }

                if (autorizado) {
                    PantallaDocente(
                        academicoAcceso = academicoAcceso,
                        usuarioAcceso = usuarioAcceso,
                        usuarioId = idActual,
                        nombreUsuario = nombreActual,
                        onLogout = { cerrarSesion() }
                    )
                } else {
                    LaunchedEffect(Unit) { cerrarSesion() }
                }
            }
        }
    }
}
