# Smart-Volt

**Control de asistencia en faenas para Android.**

Smart-Volt permite a los operarios registrar su entrada y salida, a los supervisores consultar la asistencia de su equipo y a los administradores gestionar usuarios y faenas. La aplicación funciona de forma autónoma en modo local y puede sincronizar marcaciones con un backend en Railway.

> **Prototipo académico.** La aplicación comprueba el GPS y el estado del Bluetooth del teléfono. La detección de la baliza se simula para la demostración.

[Inicio rápido](#inicio-rápido) · [Roles](#roles) · [Marcaciones](#marcaciones) · [Arquitectura](#arquitectura) · [Backend y API](#backend-y-api) · [Pruebas](#pruebas)

## Inicio rápido

### Requisitos

- Android Studio compatible con AGP 9.4.1, JDK 25 para Gradle y Android SDK 37.
- Dispositivo con Android 7.0 (API 24) o superior. Para completar una entrada con GPS, usa un teléfono físico con Bluetooth y ubicación precisa.

### Ejecutar en modo local

1. Clona el repositorio.

   ```bash
   git clone https://github.com/el-ronal/Smart-Volt-v2.git
   cd Smart-Volt-v2
   ```

2. Abre la carpeta raíz en Android Studio, sincroniza Gradle y ejecuta la variante `debug`.
3. Selecciona **Modo local** en la pantalla de inicio de sesión.
4. Ingresa como administrador, asigna una faena activa a `OP-001` y luego inicia sesión como operario para probar una marcación.

La app crea cuatro cuentas y dos faenas de ejemplo al inicializar la base local. La contraseña de demostración de las cuatro cuentas es `123456`.

| Rol | ID |
| --- | --- |
| Administrador | `AD-001` |
| Supervisor | `SU-001` |
| Prevencionista | `PR-001` |
| Operario | `OP-001` |

El operario de demostración tiene asignado a `SU-001` como supervisor. Puedes usar una faena inicial o configurar una con coordenadas cercanas para probar el GPS.

## Roles

| Rol | Funciones |
| --- | --- |
| Operario | Consultar la faena asignada, registrar entrada y salida, revisar el historial y solicitar justificaciones. |
| Supervisor | Consultar el personal a cargo y revisar el estado de asistencia del equipo. |
| Administrador | Crear y editar usuarios y faenas, gestionar su estado y asignar supervisores y faenas. |
| Prevencionista | Registrar incidencias de seguridad desde el panel de prevención. La cuenta de demostración está disponible en modo local. |

## Marcaciones

Para registrar una entrada, el operario debe tener una faena activa con coordenadas. En **Control de asistencia**, comprueba el Bluetooth, activa **Simular baliza detectada** y concede el permiso de ubicación precisa.

| Criterio GPS | Regla |
| --- | --- |
| Antigüedad de la lectura | Hasta 15 segundos |
| Margen de error reportado | Hasta 30 m |
| Distancia a la faena más el margen de error | Hasta 100 m |
| Ubicación marcada como simulada por Android | Se rechaza |

La app vuelve a comprobar el GPS al pulsar **Registrar entrada**. La salida se guarda directamente y conserva la faena de la entrada. Ambas marcaciones aparecen en **Historial**. Si la faena de entrada ya no está disponible, el operario puede solicitar una justificación desde esa pantalla.

La ubicación inyectada por un emulador suele estar marcada como simulada. En dispositivos sin adaptador Bluetooth, la opción **Simular Bluetooth** permite probar el flujo de demostración.

## Arquitectura

| Componente | Tecnologías y responsabilidades |
| --- | --- |
| [App Android](app/) | Kotlin, Jetpack Compose, Material 3 y Navigation Compose. La interfaz sigue MVVM y observa el estado de los ViewModels mediante `StateFlow`. |
| [Persistencia Android](app/schemas/) | Room sobre SQLite para almacenar usuarios, faenas, asignaciones, marcaciones e incidencias. |
| [Backend](backend/) | Java 21 y Spring Boot 3.4.5. Expone la API REST y accede a la base de datos con `JdbcClient`. Usa H2 en desarrollo local y PostgreSQL en despliegues. |
| Sincronización | Retrofit para las solicitudes HTTP y WorkManager para reintentar el envío de marcaciones pendientes. |

En **Modo local**, la app guarda los datos en `smart_volt_local.db` y funciona con el backend apagado. En **Nube Railway**, consulta el directorio del servidor, guarda una copia en otra base Room y envía las marcaciones pendientes cuando se recupera la conexión. Las justificaciones de asistencia se revisan en el dispositivo y las incidencias de seguridad también se guardan localmente.

## Backend y API

### Ejecutar el backend local

Con JDK 21 disponible para la compilación del backend, ejecuta este comando desde la raíz del repositorio.

```bash
./gradlew -p backend bootRun
```

En Windows, usa `gradlew.bat -p backend bootRun`. El perfil `local` usa H2 persistente en `backend/data` y admite la cuenta de prueba `OP-001` con contraseña `123456`.

- [Estado de la API](http://localhost:8080/api/health)
- [Swagger UI](http://localhost:8080/swagger-ui/index.html)
- [Esquema OpenAPI](http://localhost:8080/v3/api-docs)

### Desplegar en Railway

1. Crea un servicio PostgreSQL y un servicio para el backend en el mismo proyecto. Configura `backend` como directorio raíz del servicio de la API. Allí se encuentra el [Dockerfile](backend/Dockerfile).
2. Define `SPRING_PROFILES_ACTIVE=prod` y vincula `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER` y `PGPASSWORD` al servicio PostgreSQL. Usa el host interno. Railway asigna el puerto HTTP mediante `PORT`.
3. Genera un dominio HTTPS y verifica que `/api/health` responda `{"status":"UP"}`.
4. En una base nueva, crea la primera cuenta administradora en la tabla `usuarios`. Completa los campos `id`, `nombre_completo`, `cargo`, `rol` con el valor `ADMINISTRADOR` y `contrasena_hash` con un hash BCrypt de una contraseña propia.
5. Agrega la URL del backend al archivo `local.properties` en la raíz del proyecto, junto con las propiedades existentes.

   ```properties
   smartVoltRailwayUrl=https://TU-BACKEND.up.railway.app
   ```

6. Sincroniza Gradle, vuelve a ejecutar la app e inicia sesión en **Nube Railway** con una cuenta del servidor. El primer inicio de sesión en este modo requiere conexión.

Para conectar el backend a otra instancia PostgreSQL, activa el perfil `postgres` y configura `SPRING_DATASOURCE_URL` con la URL JDBC, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`.

### Rutas principales

| Método y ruta | Uso |
| --- | --- |
| `GET /api/health` | Comprueba la disponibilidad del servidor. |
| `POST /api/sesion` | Autentica con HTTP Basic y devuelve el token y el directorio del usuario. |
| `GET /api/directorio` | Consulta los usuarios, las faenas y las asignaciones visibles según el rol. |
| `GET /api/usuarios` y `GET /api/faenas` | Listan usuarios y faenas para administradores. |
| `/api/admin/usuarios` y `/api/admin/faenas` | Agrupan las operaciones administrativas de creación, edición, cambio de estado y archivo o desactivación. |
| `POST /api/marcaciones` | Registra una entrada o salida. Un reintento con el mismo UUID y los mismos datos devuelve el registro existente. |
| `GET /api/marcaciones` | Consulta el historial del operario autenticado. |

El servidor admite una entrada y una salida por operario y jornada. La salida debe corresponder a la misma faena. En la solicitud, `fechaHora` y `jornada` se expresan en milisegundos Unix. La entrada y la salida comparten el mismo valor de `jornada`.

La API responde con `201` al crear una marcación, `200` al reconocer un reintento idéntico, `409` ante un conflicto y `422` cuando los datos o la asignación son inválidos.

## Pruebas

Ejecuta los comandos desde la raíz del repositorio.

```bash
# Pruebas unitarias de Android
./gradlew testDebugUnitTest

# Pruebas instrumentadas con un dispositivo o emulador conectado
./gradlew connectedDebugAndroidTest
```

- `ReglasEntradaTest` cubre los requisitos de entrada y el cálculo del radio GPS con el margen de error.
- `AsistenciaDAOTest` comprueba que la capa de datos exija la validación al registrar una entrada.
