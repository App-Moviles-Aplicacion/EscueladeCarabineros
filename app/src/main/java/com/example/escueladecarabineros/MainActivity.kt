package com.example.escueladecarabineros

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.escueladecarabineros.datos.AcademicoRemoto
import com.example.escueladecarabineros.datos.BaseDatos
import com.example.escueladecarabineros.datos.SesionManager
import com.example.escueladecarabineros.datos.Supabase
import com.example.escueladecarabineros.datos.UsuarioRemoto
import com.example.escueladecarabineros.navegacion.Navegacion
import com.example.escueladecarabineros.pantallas.Aviso

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = BaseDatos.getDatabase(applicationContext)
        val sesion = SesionManager(applicationContext)

        Supabase.iniciar(sesion)
        Aviso.iniciar(applicationContext)

        val usuarioRepo = UsuarioRemoto()
        val academicoRepo = AcademicoRemoto(database.descargaDao())

        setContent {
            Navegacion(usuarioAcceso = usuarioRepo, academicoAcceso = academicoRepo, sesion = sesion)
        }
    }
}
