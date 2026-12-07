package com.example.smartvolt.datos.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.modelo.Usuario
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.util.FechaHoraUtils
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AsistenciaDAOTest {

    private lateinit var baseDatos: AppDataBase
    private lateinit var asistenciaDAO: AsistenciaDAO
    private lateinit var usuarioDAO: UsuarioDAO

    @Before
    fun configurarBaseDatos() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()

        baseDatos = Room.inMemoryDatabaseBuilder(
            contexto,
            AppDataBase::class.java
        )
            .allowMainThreadQueries()
            .build()

        asistenciaDAO = baseDatos.asistenciaDAO()
        usuarioDAO = baseDatos.usuarioDAO()
    }

    @After
    fun cerrarBaseDatos() {
        baseDatos.close()
    }

    @Test
    fun entradaSinValidacionesEsRechazada() = runBlocking {
        val usuario = Usuario("OP-SIN-VALIDACION", "hash", "Prueba", "Operario", "OPERARIO")
        usuarioDAO.agregarUsuario(usuario)
        var rechazada = false
        try {
            asistenciaDAO.registrarSiguienteMarcacion(usuario.id, 1000L)
        } catch (_: IllegalStateException) {
            rechazada = true
        }
        assertTrue(rechazada)
        assertEquals(null, asistenciaDAO.obtenerUltimaAsistencia(usuario.id))
    }

    @Test
    fun registrarSecuenciaDeAsistenciaCorrectamente() = runBlocking {

        // Crear un usuario de prueba.
        val usuario = Usuario(
            id = "OP-TEST",
            contrasenaHash = "hash_prueba",
            nombreCompleto = "Usuario de Prueba",
            cargo = "Operario",
            rol = "OPERARIO"
        )

        usuarioDAO.agregarUsuario(usuario)

        crearFaena(1)
        crearFaena(2)
        usuarioDAO.asignarFaena(usuario.id, 1)

        // Primera marcación: debe ser ENTRADA.
        val primera = asistenciaDAO.registrarSiguienteMarcacion(
            usuarioId = usuario.id,
            fechaHora = 1000L,
            marcacionValidada = true,
            faenaValidadaId = 1,
            tipoEsperado = "ENTRADA"
        )

        assertEquals("ENTRADA", primera.tipo)
        assertEquals("DEMO_BLE_GPS", primera.metodoRegistro)

        usuarioDAO.asignarFaena(usuario.id, 2)
        assertEquals(-1L, usuarioDAO.agregarUsuario(usuario.copy(nombreCompleto = "Duplicado")))
        assertEquals(usuario.nombreCompleto, usuarioDAO.obtenerUsuarioPorId(usuario.id)?.nombreCompleto)

        try {
            asistenciaDAO.registrarSiguienteMarcacion(usuario.id, 2000L, tipoEsperado = "SALIDA")
            fail("La salida también requiere Bluetooth y GPS")
        } catch (_: IllegalStateException) {
        }
        try {
            asistenciaDAO.registrarSiguienteMarcacion(
                usuario.id, 2000L, marcacionValidada = true, tipoEsperado = "SALIDA", faenaValidadaId = 2
            )
            fail("La salida se debe validar en la faena de entrada")
        } catch (_: IllegalStateException) {
        }

        // Segunda marcación: debe ser SALIDA.
        val segunda = asistenciaDAO.registrarSiguienteMarcacion(
            usuarioId = usuario.id,
            fechaHora = 2000L,
            marcacionValidada = true,
            faenaValidadaId = 1,
            bluetoothSimulado = true,
            tipoEsperado = "SALIDA"
        )

        assertEquals("SALIDA", segunda.tipo)
        assertEquals("DEMO_BLE_SIMULADO_GPS", segunda.metodoRegistro)
        assertEquals(primera.asignacionId, segunda.asignacionId)
        assertEquals(primera.jornada, segunda.jornada)

        // Tercera marcación: debe volver a ser ENTRADA.
        val tercera = asistenciaDAO.registrarSiguienteMarcacion(
            usuarioId = usuario.id,
            fechaHora = 3000L,
            marcacionValidada = true,
            faenaValidadaId = 2,
            tipoEsperado = "ENTRADA"
        )

        assertEquals("ENTRADA", tercera.tipo)

        assertNotEquals(primera.asignacionId, tercera.asignacionId)
        assertNotNull(primera.uuid)
        assertEquals("PENDIENTE", primera.estadoSincronizacion)
        assertEquals(3, asistenciaDAO.listarAsistenciasPorUsuario(usuario.id).first().size)
    }

    @Test
    fun justificacionDeSalidaNocturnaYCorreccionConservanLaEntradaOriginal() = runBlocking {
        usuarioDAO.agregarUsuario(Usuario("SU-A", "hash", "Supervisor A", "Supervisor", "SUPERVISOR"))
        usuarioDAO.agregarUsuario(Usuario("SU-B", "hash", "Supervisor B", "Supervisor", "SUPERVISOR"))
        usuarioDAO.agregarUsuario(Usuario("OP-A", "hash", "Operario A", "Operario", "OPERARIO",
            supervisorId = "SU-A"))
        crearFaena(1)
        usuarioDAO.asignarFaena("OP-A", 1)

        val hoy = FechaHoraUtils.inicioDia(System.currentTimeMillis())
        val anoche = hoy - 3_600_000L
        val entrada = asistenciaDAO.registrarSiguienteMarcacion("OP-A", anoche, marcacionValidada = true, faenaValidadaId = 1)
        asistenciaDAO.solicitarIncidencia("OP-A", anoche, "SALIDA", hoy, "Olvidé marcar")
        val solicitud = asistenciaDAO.listarIncidencias("OP-A").first().single()
        assertTrue(asistenciaDAO.listarIncidenciasEquipo("SU-B").first().isEmpty())
        try {
            asistenciaDAO.resolverIncidencia(solicitud.id, "SU-B", true, "")
            fail("El supervisor de otro equipo no puede resolver la solicitud")
        } catch (_: IllegalStateException) {
        }
        asistenciaDAO.resolverIncidencia(solicitud.id, "SU-A", true, "")
        val marcas = asistenciaDAO.obtenerHistorial("OP-A")
        assertEquals(2, FechaHoraUtils.agruparJornadas(marcas).getValue(anoche).size)
        assertEquals("JUSTIFICACION", marcas.last().metodoRegistro)
        assertEquals(entrada.asignacionId, marcas.last().asignacionId)

        val horaAprobada = anoche + 60_000
        asistenciaDAO.solicitarIncidencia("OP-A", anoche, "ENTRADA", horaAprobada, "Hora incorrecta")
        val correccion = asistenciaDAO.listarIncidencias("OP-A").first().first()
        asistenciaDAO.resolverIncidencia(correccion.id, "SU-A", true, "")
        val resuelta = asistenciaDAO.listarIncidencias("OP-A").first().first()
        assertEquals("ACEPTADA", resuelta.estado)
        assertEquals(horaAprobada, resuelta.horaPropuesta)
        assertEquals(anoche, asistenciaDAO.obtenerHistorial("OP-A").first().fechaHora)

        asistenciaDAO.solicitarIncidencia("OP-A", anoche, "ENTRADA", horaAprobada, "Segunda solicitud")
        val pendiente = asistenciaDAO.listarIncidencias("OP-A").first().first()
        asistenciaDAO.resolverIncidencia(pendiente.id, "SU-A", false, "Faltan antecedentes")
        val rechazada = asistenciaDAO.listarIncidencias("OP-A").first().first()
        assertEquals("RECHAZADA", rechazada.estado)
        assertEquals("Faltan antecedentes", rechazada.motivoRechazo)
    }

    private suspend fun crearFaena(id: Long) {
        baseDatos.faenaDAO().agregarFaena(Faena(id, "Faena $id", "Santiago", "", "", ""))
    }
}
