# Repositorio Móvil ESUCAR

Aplicación móvil Android para la **Escuela de Suboficiales de Carabineros (ESUCAR)**. Centraliza los materiales de estudio por asignatura y unidad, permite llevar el avance de estudio y abre un canal de consultas entre estudiantes y docentes.

Proyecto de la asignatura **DESARROLLO DE APLICACIONES MOVILES_003D** Duoc UC, Sede Plaza Vespucio.

## Equipo N.º *3*

- *Jonathan Canales*
- *Elizabeth Cabrera*

## El problema

Los materiales de apoyo (lecturas, guías, presentaciones) se distribuyen por correo, mensajería y carpetas sueltas. Los estudiantes no tienen un lugar único para estudiar desde el teléfono, medir su avance ni consultar dudas al docente fuera de clases.

## Funcionalidades

**Estudiante**
- Registro e inicio de sesión.
- Navegación por asignaturas y unidades temáticas.
- Visualización de materiales de apoyo.
- Marcar materiales como **estudiados** y ver una **barra de progreso**.
- **Descarga de materiales para verlos sin conexión**.
- Envío de consultas al docente y recepción de sus respuestas (mensajes).

**Docente**
- Inicio de sesión con rol de docente.
- **Carga de materiales** en una unidad.
- Recepción de consultas por asignatura y unidad, y respuesta a los estudiantes.

**General**
- Navegación protegida por sesión y por rol (estudiante / docente).
- Contador de mensajes nuevos y avisos dentro de la app.

## Tecnologías

| Área | Herramienta |
|---|---|
| Lenguaje | Kotlin |
| Interfaz | Jetpack Compose (Material 3) |
| Navegación | Navigation Compose |
| Asincronía | Corrutinas de Kotlin (`suspend`, `launch`, `async/await`) |
| Backend | Supabase (PostgreSQL, Auth y Storage) mediante API REST |
| Almacenamiento local | Room (SQLite) para el modo sin conexión |
| Compilación | Gradle (Kotlin DSL) |

**Versiones:** `minSdk 24` · `targetSdk 36` · `compileSdk 37`

## Arquitectura

```
app/src/main/java/com/example/escueladecarabineros/
├── MainActivity.kt        # Punto de entrada de la app
├── datos/                 # Acceso a datos
│   ├── Supabase.kt        # Cliente HTTP hacia Supabase (token, renovación)
│   ├── SupabaseConfig.kt  # URL y clave pública del proyecto
│   ├── UsuarioAcceso.kt   # Interfaz de usuarios / autenticación
│   ├── UsuarioRemoto.kt   # Implementación con Supabase Auth
│   ├── AcademicoAcceso.kt # Interfaz de asignaturas, materiales, progreso, mensajes
│   ├── AcademicoRemoto.kt # Implementación con Supabase
│   ├── BaseDatos.kt       # Base local Room
│   ├── DescargaDao.kt     # Consultas de descargas locales
│   ├── Archivos.kt        # Descarga y lectura de archivos
│   ├── SesionManager.kt   # Almacenamiento de la sesión
│   ├── Usuario.kt
│   └── Material.kt        # Modelos de datos
├── navegacion/
│   └── Navegacion.kt      # Rutas y control de acceso por rol
└── pantallas/
    ├── PantallaLogin.kt
    ├── PantallaRegistro.kt
    ├── PantallaEstudiante.kt
    ├── PantallaDocente.kt
    ├── PantallaMensajes.kt
    ├── ComponentesComunes.kt
    └── Conexion.kt
```

Las pantallas usan las **interfaces** (`...Acceso`), cuyas implementaciones (`...Remoto`) se comunican con Supabase a través de `Supabase.kt`. Solo las **descargas** se guardan localmente en Room; el resto de los datos vive en Supabase.

## Cómo ejecutar el proyecto

### Requisitos
- [Android Studio](https://developer.android.com/studio) (versión reciente)
- Un celular Android con **Depuración USB** activada, o un emulador
- Conexión a internet (para sincronizar Gradle y conectarse a Supabase)

### Pasos
1. Clona el repositorio:
   ```bash
   git clone <URL_DEL_REPOSITORIO>
   ```
2. Abre Android Studio y elige **Open**, seleccionando la carpeta del proyecto (la que contiene `settings.gradle.kts`).
3. Espera a que termine el **Gradle sync** (la primera vez puede tardar varios minutos).
4. Si Android Studio muestra un error de *SDK location*, elimina el archivo `local.properties`; se regenerará con tu ruta.
5. Conecta tu dispositivo o inicia un emulador y presiona **Run ▶**.

### Uso
1. Crea una cuenta desde **Registro**, eligiendo el rol **Estudiante** o **Docente**.
2. Inicia sesión.
3. Como docente: publica un material en una unidad. Como estudiante: explóralo, márcalo como estudiado, descárgalo y envía una consulta.

> **Nota:** la app se conecta a un proyecto de Supabase propio del equipo. Si el proyecto está pausado o fue eliminado, el registro y el inicio de sesión no funcionarán.

Equipo N.º *3* · Docente: *Patricio Hernandez* · Duoc UC, sede Plaza Vespucio
