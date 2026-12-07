[README.md](https://github.com/user-attachments/files/34797828/README.md)
# ⚡ Smart-Volt

**Control de asistencia en faena con validación de ubicación GPS y Bluetooth.**

Smart-Volt es una aplicación Android nativa que permite a los operarios registrar su entrada y salida de una faena, a los supervisores monitorear a su equipo y a los administradores gestionar usuarios y faenas. La entrada requiere Bluetooth, una baliza de demostración y GPS dentro del radio de la faena. La salida conserva la faena de entrada y se guarda directamente. El servidor permite una entrada y una salida por operario y jornada.

> ⚠️ **Proyecto académico / prototipo.** La baliza Bluetooth es **simulada** (ver [Alcance y limitaciones](#-alcance-y-limitaciones)). No debe usarse como sistema certificado de asistencia.

---

## Elegir el modo en Android Studio

Abre la carpeta que contiene `settings.gradle.kts`. Ejecuta la variante `debug`. El login recuerda el último modo seleccionado al intentar ingresar.

* **Modo local** funciona con el backend apagado. En una instalación nueva usa `AD-001` y `123456`, crea una faena, asigna un operario y vuelve a abrir la app. Puedes comprobar la persistencia en Database Inspector, en `smart_volt_local.db`. La cuenta local de prevención es `PR-001` con la misma clave de demostración.
* **Nube Railway** requiere iniciar sesión con internet. Agrega `smartVoltRailwayUrl=https://TU-BACKEND.up.railway.app` a `local.properties` junto a las propiedades existentes, sincroniza Gradle y vuelve a ejecutar la aplicación. Usa una cuenta creada en PostgreSQL. La app consulta el directorio del servidor y conserva su copia en una base Room independiente.
* Para probar la separación, crea una faena en modo local, cambia a Railway desde el login y verifica la lista con una cuenta administradora. Al regresar al modo local, la faena sigue allí. La app nunca exporta automáticamente la base local.

## Preparar Railway

1. Crea PostgreSQL y el servicio del backend en el mismo proyecto. Selecciona como raíz del servicio la carpeta `backend` (incluye el prefijo de la carpeta del proyecto si corresponde). Allí está el Dockerfile con Java 21.
2. En el servicio del backend define `SPRING_PROFILES_ACTIVE=prod`. Crea referencias a `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER` y `PGPASSWORD` del servicio PostgreSQL. Usa el host interno. El servidor lee el puerto HTTP desde `PORT`.
3. Genera un dominio HTTPS para el backend. Abre `/api/health` y comprueba que devuelve `{"status":"UP"}`.
4. En una base nueva, crea la primera cuenta administradora en PostgreSQL. Con una conexión administrativa, usa parámetros para insertar en `usuarios` los campos `id`, `nombre_completo`, `cargo`, `rol` (`ADMINISTRADOR`) y `contrasena_hash` (hash BCrypt de una clave propia). El perfil de producción nunca carga las cuentas de demostración del teléfono.
5. Con la cuenta de Railway, crea una faena y un operario desde Android. Verifica en Swagger o en PostgreSQL que aparecen. Para demostrar la cola, inicia sesión online como operario, marca sin internet en su faena y recupera la red. Compara el UUID en el historial local con `GET /api/marcaciones`. El modo local no programa envíos. Las incidencias de seguridad del panel de prevención se guardan en Room.

## 📑 Contenido

- [Funcionalidades](#-funcionalidades)
- [Roles del sistema](#-roles-del-sistema)
- [Cómo funciona la validación de asistencia](#-cómo-funciona-la-validación-de-asistencia)
- [Tecnologías](#-tecnologías)
- [Arquitectura](#-arquitectura)
- [Base de datos](#-base-de-datos)
- [Instalación y ejecución](#-instalación-y-ejecución)
- [Usuarios de prueba](#-usuarios-de-prueba)
- [Pruebas](#-pruebas)
- [Alcance y limitaciones](#-alcance-y-limitaciones)
- [Equipo](#-equipo)

---

## ✨ Funcionalidades

- 🔐 **Inicio de sesión por ID y contraseña**, con redirección automática según el rol.
- 📍 **Validación de entrada con GPS real**: rechaza ubicaciones simuladas, lecturas antiguas, baja precisión y distancias fuera de rango.
- 📶 **Verificación de Bluetooth** del teléfono y baliza de demostración.
- 🕒 **Alternancia automática entrada/salida**: el sistema decide la siguiente marcación según la última registrada.
- 📋 **Historial de asistencia** por trabajador, con etiqueta del método de registro.
- 👥 **Gestión de usuarios** (crear, editar, activar/desactivar, eliminar, asignar supervisor y faena).
- 🏗️ **Gestión de faenas** con coordenadas, estado y fechas.
- 📊 **Panel del supervisor**: personal a cargo, asistencia del equipo y reportes de actividad.
- 🌱 **Datos iniciales idempotentes**: dos faenas de prueba y tres usuarios se cargan al crear la base local por primera vez.
- ✨ **Splash animado** e identidad visual propia (paleta verde Smart-Volt).

## 👤 Roles del sistema

| Rol | Qué puede hacer |
| --- | --- |
| **Operario** | Ver su faena asignada, validar y registrar entrada/salida, consultar historial y perfil. |
| **Supervisor** | Ver su personal a cargo, la asistencia de su equipo y reportes de estado (en jornada, entradas, salidas, sin marcaciones). |
| **Administrador** | Crear y administrar usuarios y faenas, asignar supervisores y faenas a los operarios. |

## 🛰️ Cómo funciona la validación de asistencia

Para habilitar **Registrar entrada** deben cumplirse **todas** estas condiciones:

1. ✅ El operario tiene una **faena activa** asignada y con coordenadas configuradas.
2. ✅ **Bluetooth** del teléfono encendido (con permiso `BLUETOOTH_CONNECT` en Android 12+).
3. ✅ **Baliza detectada** (en esta versión, mediante un interruptor de demostración).
4. ✅ **GPS válido**, con estas reglas:

| Regla | Valor |
| --- | --- |
| Permiso de ubicación | Precisa (`ACCESS_FINE_LOCATION`) |
| Ubicación simulada (mock) | Rechazada |
| Antigüedad de la lectura | ≤ 15 segundos |
| Precisión del GPS | ≤ 30 m |
| Distancia a la faena + margen de error | ≤ 100 m |

Además:

- El GPS se **vuelve a verificar al presionar el botón**, nunca se reutiliza una lectura anterior.
- La **capa de datos (DAO) también exige la validación**: aunque alguien saltara la interfaz, Room rechaza cualquier marcación sin validar.
- La marcación se ejecuta dentro de **una transacción** y un `Mutex` evita dobles pulsaciones.
- Si el estado de la jornada cambió mientras se marcaba, la operación se rechaza (`tipoEsperado`).

## 🧰 Tecnologías

| Área | Tecnología |
| --- | --- |
| Lenguaje | Kotlin 2.2.10 |
| Interfaz | Jetpack Compose + Material 3 |
| Navegación | Navigation Compose |
| Arquitectura | MVVM + Repositorios |
| Base de datos | Room 2.7.0 (SQLite) con KSP |
| Concurrencia | Corrutinas y Flow / StateFlow |
| Seguridad | PBKDF2 (SHA-256) con sal aleatoria, 120.000 iteraciones |
| Sensores | `LocationManager` (GPS) y `BluetoothManager` |
| Pruebas | JUnit 4, Espresso / AndroidX Test |
| Build | Gradle (Kotlin DSL), AGP 9.4.1 · `minSdk 24` · `targetSdk 37` |

## 🏛️ Arquitectura

```
app/src/main/java/com/example/smartvolt/
├── MainActivity.kt          # Punto de entrada y splash
├── modelo/                  # Entidades Room: Usuario, Faena, Asistencia
├── datos/
│   ├── local/               # AppDataBase, DAO, FaenasIniciales y UsuariosIniciales
│   ├── repositorio/         # Repositorios (acceso a datos)
│   └── seguridad/           # GestorContrasenas (PBKDF2)
├── servicios/               # ValidacionEntrada (GPS/Bluetooth) y ReglasEntrada
├── viewmodel/               # Login, Usuario, Faena y Asistencia (+ factories)
├── ui/
│   ├── navigation/          # Rutas y NavHost
│   ├── components/          # Componentes reutilizables
│   ├── theme/               # Colores, tipografía y tema
│   └── view/                # Pantallas: splash, login, operario, supervisor, administrador
└── util/                    # Utilidades (formato de fecha)
```

El flujo es **Vista (Compose) → ViewModel → Repositorio → DAO → Room**, con el estado de la interfaz expuesto mediante `StateFlow`.

El backend Spring Boot está en `backend/` y separa las responsabilidades en paquetes pequeños:

```text
backend/src/main/java/com/smartvolt/backend/
├── SmartVoltBackend.java
├── config/       # Seguridad, Swagger y datos locales de demostración
├── controller/   # Endpoints REST
├── dto/          # JSON de entrada y salida
├── repository/   # Consultas JDBC a PostgreSQL o H2
├── security/     # Emisión y validación de tokens Bearer
└── service/      # Reglas de negocio de directorio y asistencia
```

Los controladores traducen solicitudes HTTP; los servicios aplican las reglas; los repositorios ejecutan SQL con `JdbcClient`. El proyecto no usa JPA: mantiene SQL explícito para que el acceso a datos sea más fácil de seguir.

## 🗄️ Base de datos

Room con **5 tablas** (versión actual: **1** de la nueva base local), esquema exportado en `app/schemas/`.

| Tabla | Descripción | Campos principales |
| --- | --- | --- |
| `usuarios` | Trabajadores del sistema | `id` (PK), `contrasenaHash`, `nombreCompleto`, `cargo`, `rol`, `activo`, `supervisorId`, `faenaId` |
| `faenas` | Lugares de trabajo | `id` (PK), `nombre`, `ubicacion`, `descripcion`, `fechaInicio`, `fechaTermino`, `activa`, `latitud`, `longitud` |
| `asistencias` | Marcaciones | `usuarioId`, `fechaHora`, `tipo`, `asignacionId`, `uuid`, `jornada`, `estadoSincronizacion` |
| `asignaciones_faena` | Historial de faenas del operario | `usuarioId`, `faenaId`, `inicio`, `fin` |
| `incidencias_asistencia` | Solicitudes y decisiones locales | `usuarioId`, `jornada`, `marcacionId`, `horaPropuesta`, `estado`, `supervisorId` |

- Las contraseñas **nunca se guardan en texto plano**: se almacena un hash con formato `v2$algoritmo$iteraciones$sal$hash`.
- La base local `smart_volt_local.db` empieza en la versión 1 y carga las faenas y los usuarios de demostración al crearse. Las cuentas y faenas que se editen o eliminen después conservan esos cambios al reiniciar.
- Las entradas identifican si se usó Bluetooth real o simulado. Las salidas normales llevan el método `SALIDA`. Las marcaciones agregadas tras una aprobación llevan `JUSTIFICACION`.

### Faenas iniciales de prueba

| Faena | Latitud | Longitud |
| --- | ---: | ---: |
| DUOC PADRE ALONSO DE OVALLE | -33.446327 | -70.657515 |
| PLAZA CONSTITUCION | -33.441754 | -70.654102 |

## 🚀 Instalación y ejecución

### Requisitos

- Android Studio (versión reciente compatible con AGP 9.x) y JDK 25 para ejecutar Gradle
- **Teléfono Android físico** con Bluetooth y GPS (recomendado probar al aire libre)

### Pasos

1. Clona el repositorio:
   ```bash
   git clone https://github.com/<tu-usuario>/Smart-Volt.git
   ```
2. Abre la carpeta en Android Studio con **File > Open** y espera la sincronización de Gradle.
3. Ejecuta **Build > Make Project**.
4. Conecta el teléfono y presiona **Run**.

### Probar el registro de entrada

1. Inicia sesión como **administrador** → **Faenas** → asigna una de las faenas iniciales al operario.
2. Cierra sesión e ingresa como **operario** → **Control de asistencia**.
3. Pulsa **Activar / comprobar Bluetooth** y acepta los permisos.
4. Activa **Simular baliza detectada**.
5. Pulsa **Activar / comprobar ubicación** y concede ubicación **precisa**.
6. Si estás a menos de 100 m de la faena, pulsa **Registrar entrada**.
7. Revisa el resultado en **Historial**. Pulsa **Registrar salida** para cerrar la jornada en esa misma faena.

> 💡 En un **emulador** la ubicación inyectada es marcada como simulada por Android y **la app la rechaza a propósito**. Para probar el flujo exitoso usa un teléfono físico cerca de las coordenadas de la faena, o edita la faena con las coordenadas de donde estés.

## 🔑 Usuarios de prueba

Creados automáticamente al abrir la app por primera vez:

| Rol | ID | Contraseña |
| --- | --- | --- |
| Operario | `OP-001` | `123456` |
| Supervisor | `SU-001` | `123456` |
| Administrador | `AD-001` | `123456` |

`OP-001` queda asignado a `SU-001` como supervisor. **Estas credenciales son solo para pruebas.**

## 🧪 Pruebas

```bash
# Pruebas unitarias (reglas de entrada y radio GPS)
./gradlew testDebugUnitTest

# Pruebas instrumentadas (DAO de asistencia, requiere dispositivo/emulador)
./gradlew connectedDebugAndroidTest
```

- `ReglasEntradaTest`: verifica que se exijan todos los requisitos y el cálculo de distancia + margen de precisión.
- `AsistenciaDAOTest`: verifica que la capa de datos bloquee marcaciones sin validar.

## ⚠️ Alcance y limitaciones

Esto es un prototipo y conviene ser transparentes:

- **La baliza Bluetooth es simulada.** El Bluetooth del teléfono se verifica de verdad, pero no se escanea ninguna baliza BLE física. Por eso la entrada no acredita presencia vía Bluetooth.
- `Location.isMock` **no detecta todos los tipos de suplantación de GPS**.
- Si el dispositivo no tiene adaptador, **Simular Bluetooth** permite probar ambas marcaciones. Si la faena de entrada ya no está disponible, el operario puede solicitar una justificación desde Historial.
- En modo Railway, Android guarda las marcaciones en el dispositivo y las envía cuando recupera la conexión. Las justificaciones todavía se revisan en la base local.
- En instalaciones anteriores, `asistencia_faena_db` permanece en el dispositivo. La app usa la nueva base y empieza con los datos de demostración.

### 🔭 Próximos pasos

- Detección real de balizas BLE (escaneo con `BluetoothLeScanner`).
- Compartir usuarios, faenas y justificaciones entre dispositivos.
- Reportes exportables (PDF / Excel) para supervisores.
- Unificar la política de contraseñas entre login y gestión de usuarios.

## API REST

Android usa Retrofit para comunicarse con Spring Boot. El directorio entrega usuarios, faenas y asignaciones vigentes. Los endpoints administrativos requieren cuenta de administrador. DELETE archiva usuarios y desactiva faenas para conservar el historial y sus relaciones.

| Método | Ruta | Uso |
| --- | --- | --- |
| POST | `/api/sesion` | Inicia sesión con Basic Auth y devuelve el directorio |
| GET | `/api/health` | Comprueba que la API está disponible para la plataforma |
| GET | `/api/directorio` | Obtiene el catálogo visible según el rol |
| GET | `/api/usuarios` | Lista usuarios para el administrador |
| POST | `/api/admin/usuarios` | Crea usuario |
| PUT | `/api/admin/usuarios/{id}` | Edita los datos del usuario |
| PUT | `/api/admin/usuarios/{id}/estado` | Activa o desactiva usuario |
| DELETE | `/api/admin/usuarios/{id}` | Archiva usuario sin borrar el historial |
| GET | `/api/faenas` | Lista faenas para el administrador |
| POST | `/api/admin/faenas` | Crea faena |
| PUT | `/api/admin/faenas/{id}` | Edita faena |
| PUT | `/api/admin/faenas/{id}/estado` | Activa o desactiva faena |
| DELETE | `/api/admin/faenas/{id}` | Desactiva faena y conserva asistencias anteriores |
| POST | `/api/marcaciones` | Registra o reintenta marcación mediante UUID |
| GET | `/api/marcaciones` | Lista el historial del operario autenticado |

Con el backend local activo, la documentación interactiva de Swagger está en [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) y el esquema OpenAPI en `/v3/api-docs`. En Swagger, usa **Authorize** con una cuenta Basic para iniciar sesión o administrar datos. También puedes copiar el token `token` devuelto por `POST /api/sesion` y autorizarte con Bearer.

La API rechaza entradas repetidas del mismo operario, jornada y tipo, aunque el teléfono genere otro UUID. El UUID permite reintentar la misma petición si se corta la conexión sin crear copias. La salida requiere una entrada previa de la misma jornada y faena. HTTP 409 indica duplicado o conflicto y 422 indica datos o asignación inválidos.

## Backend local

Desde la raíz del proyecto, con JDK 21 disponible para el backend. En Linux o macOS:

```sh
./gradlew -p backend bootRun
```

En Windows usa `gradlew.bat -p backend bootRun`.

El perfil `local` escucha en `0.0.0.0:8080` y usa una base H2 persistente en `backend/data`. La cuenta de prueba `OP-001` usa la contraseña `123456`. El perfil `postgres` se activa con `SPRING_PROFILES_ACTIVE=postgres` y recibe la conexión mediante `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. Ese perfil requiere usuarios y faenas propios. Para Railway o Render configura Java 21, `SPRING_PROFILES_ACTIVE=postgres`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. La plataforma asigna `PORT` automáticamente. Configura `SMARTVOLT_BIND_ADDRESS=0.0.0.0` y usa `/api/health` como ruta de comprobación de disponibilidad. En Supabase copia la cadena JDBC de PostgreSQL con el host y puerto que indica el proyecto. Para acceder fuera del entorno local, configura HTTPS antes de habilitar el acceso.

`POST /api/marcaciones` usa autenticación HTTP Basic y toma el ID del operario de la cuenta autenticada. `fechaHora` es la hora original en milisegundos Unix. `jornada` usa el mismo formato y el mismo valor para la entrada y la salida de una jornada.

```json
{
  "uuid": "2c580cf0-0378-4c7c-9642-f3072b43ac75",
  "faenaId": 1,
  "tipo": "ENTRADA",
  "fechaHora": 1785718800000,
  "jornada": 1785718800000,
  "metodoRegistro": "DEMO_BLE_GPS"
}
```

Antes de enviar el ejemplo, asigna la faena al operario y usa la hora real de su jornada. Si la faena no corresponde al operario, la API devuelve `422`. La primera recepción válida devuelve `201`. Un reintento con el mismo UUID y los mismos datos devuelve el registro original con `200`. Si el UUID ya corresponde a otra marcación, responde `409`.

Abre [http://127.0.0.1:8080/api/marcaciones](http://127.0.0.1:8080/api/marcaciones) para consultar en JSON las marcaciones del operario autenticado, de la más reciente a la más antigua.

## 👥 Equipo

| Integrante | Área |
| --- | --- |
| _Nombre 1_ | Lógica y validaciones |
| _Nombre 2_ | Diseño de interfaz |
| _Nombre 3_ | Base de datos, Bluetooth y GPS |

> Proyecto desarrollado como trabajo académico — _Institución / asignatura / año_.
