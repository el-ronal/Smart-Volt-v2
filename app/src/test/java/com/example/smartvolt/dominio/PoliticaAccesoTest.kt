package com.example.smartvolt.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaAccesoTest {

    @Test
    fun `operario solo puede marcar y consultar asistencias e incidencias`() {
        val politica = obtenerPoliticaAcceso("OPERARIO")

        assertEquals("OPERARIO", politica.rol)
        assertTrue(politica.puedeMarcarAsistencia())
        assertTrue(politica.puedeConsultarAsistencias())
        assertTrue(politica.puedeRegistrarIncidenciasSeguridad())
        assertFalse(politica.puedeGestionarUsuarios())
        assertFalse(politica.puedeGestionarFaenas())
        assertFalse(politica.puedeRevisarReportesSeguridad())
    }

    @Test
    fun `supervisor puede consultar asistencias y revisar reportes`() {
        val politica = obtenerPoliticaAcceso("SUPERVISOR")

        assertEquals("SUPERVISOR", politica.rol)
        assertTrue(politica.puedeConsultarAsistencias())
        assertTrue(politica.puedeRegistrarIncidenciasSeguridad())
        assertTrue(politica.puedeRevisarReportesSeguridad())
        assertFalse(politica.puedeMarcarAsistencia())
        assertFalse(politica.puedeGestionarUsuarios())
        assertFalse(politica.puedeGestionarFaenas())
    }

    @Test
    fun `administrador tiene permisos de gestion de usuarios y faenas`() {
        val politica = obtenerPoliticaAcceso("ADMINISTRADOR")

        assertEquals("ADMINISTRADOR", politica.rol)
        assertTrue(politica.puedeGestionarUsuarios())
        assertTrue(politica.puedeGestionarFaenas())
        assertTrue(politica.puedeConsultarAsistencias())
        assertTrue(politica.puedeRevisarReportesSeguridad())
        assertFalse(politica.puedeMarcarAsistencia())
    }

    @Test
    fun `prevencionista puede registrar y revisar seguridad sin gestionar usuarios`() {
        val politica = obtenerPoliticaAcceso("prevencionista")

        assertEquals("PREVENCIONISTA", politica.rol)
        assertTrue(politica.puedeConsultarFaenas())
        assertTrue(politica.puedeRegistrarIncidenciasSeguridad())
        assertTrue(politica.puedeRevisarReportesSeguridad())
        assertTrue(politica.puedeVerNotificaciones())
        assertFalse(politica.puedeGestionarUsuarios())
        assertFalse(politica.puedeGestionarFaenas())
        assertFalse(politica.puedeMarcarAsistencia())
    }

    @Test(expected = PermisoInsuficienteException::class)
    fun `rol desconocido lanza PermisoInsuficienteException`() {
        obtenerPoliticaAcceso("INVITADO")
    }

    @Test
    fun `excepciones de dominio conservan mensaje`() {
        val cred = CredencialesInvalidasException("Error login")
        val coord = CoordenadasInvalidasException("Latitud invalida")
        val sync = SincronizacionException("Sin red")
        val form = ValidacionFormularioException("Campo requerido")

        assertEquals("Error login", cred.message)
        assertEquals("Latitud invalida", coord.message)
        assertEquals("Sin red", sync.message)
        assertEquals("Campo requerido", form.message)
    }
}
