package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.IncidenciaDAO
import com.example.smartvolt.datos.local.dao.NotificacionDAO
import com.example.smartvolt.datos.local.dao.RegistroActividadDAO
import com.example.smartvolt.modelo.Incidencia
import com.example.smartvolt.modelo.Notificacion
import com.example.smartvolt.modelo.RegistroActividad
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RepositoriosNuevosTest {

    @Test
    fun `notificacionRepositorio delega en DAO`() = runTest {
        val dao = mockk<NotificacionDAO>(relaxed = true)
        val noti = Notificacion(id = 1L, destinatarioId = "u1", titulo = "Alerta", mensaje = "Revisar EPP")
        every { dao.listarPorUsuario("u1") } returns flowOf(listOf(noti))
        coEvery { dao.insertar(noti) } returns 1L

        val repo = NotificacionRepositorio(dao)
        val id = repo.enviar(noti)
        val lista = repo.listarPorUsuario("u1").first()
        repo.marcarComoLeida(1L)

        assertEquals(1L, id)
        assertEquals(1, lista.size)
        coVerify { dao.marcarComoLeida(1L) }
    }

    @Test
    fun `incidenciaRepositorio registra y actualiza estado`() = runTest {
        val dao = mockk<IncidenciaDAO>(relaxed = true)
        val inc = Incidencia(id = 1L, faenaId = 10L, reportadaPor = "u1", titulo = "Cable expuesto", descripcion = "Sector B")
        every { dao.listarPorFaena(10L) } returns flowOf(listOf(inc))
        coEvery { dao.insertar(inc) } returns 1L

        val repo = IncidenciaRepositorio(dao)
        val id = repo.registrar(inc)
        val lista = repo.listarPorFaena(10L).first()
        repo.actualizarEstado(1L, "CERRADA")

        assertEquals(1L, id)
        assertEquals("Cable expuesto", lista.first().titulo)
        coVerify { dao.actualizarEstado(1L, "CERRADA") }
    }

    @Test
    fun `registroActividadRepositorio registra y lista por usuario`() = runTest {
        val dao = mockk<RegistroActividadDAO>(relaxed = true)
        val reg = RegistroActividad(id = 1L, usuarioId = "u1", accion = "CREAR", entidad = "FAENA", entidadId = "10")
        every { dao.listarPorUsuario("u1") } returns flowOf(listOf(reg))
        coEvery { dao.insertar(reg) } returns 1L

        val repo = RegistroActividadRepositorio(dao)
        val id = repo.registrar(reg)
        val lista = repo.listarPorUsuario("u1").first()

        assertEquals(1L, id)
        assertEquals("CREAR", lista.first().accion)
    }
}
