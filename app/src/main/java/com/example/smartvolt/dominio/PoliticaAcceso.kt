package com.example.smartvolt.dominio

/**
 * Define los permisos de acceso por rol mediante polimorfismo.
 */
interface PoliticaAcceso {
    val rol: String
    fun puedeGestionarUsuarios(): Boolean = false
    fun puedeGestionarFaenas(): Boolean = false
    fun puedeConsultarFaenas(): Boolean = true
    fun puedeConsultarAsistencias(): Boolean = false
    fun puedeMarcarAsistencia(): Boolean = false
    fun puedeRegistrarIncidenciasSeguridad(): Boolean = false
    fun puedeRevisarReportesSeguridad(): Boolean = false
    fun puedeVerNotificaciones(): Boolean = true
}

class PoliticaOperario : PoliticaAcceso {
    override val rol: String = "OPERARIO"
    override fun puedeMarcarAsistencia(): Boolean = true
    override fun puedeConsultarAsistencias(): Boolean = true
    override fun puedeRegistrarIncidenciasSeguridad(): Boolean = true
}

class PoliticaSupervisor : PoliticaAcceso {
    override val rol: String = "SUPERVISOR"
    override fun puedeConsultarAsistencias(): Boolean = true
    override fun puedeRegistrarIncidenciasSeguridad(): Boolean = true
    override fun puedeRevisarReportesSeguridad(): Boolean = true
}

class PoliticaAdministrador : PoliticaAcceso {
    override val rol: String = "ADMINISTRADOR"
    override fun puedeGestionarUsuarios(): Boolean = true
    override fun puedeGestionarFaenas(): Boolean = true
    override fun puedeConsultarAsistencias(): Boolean = true
    override fun puedeRevisarReportesSeguridad(): Boolean = true
}

class PoliticaPrevencionista : PoliticaAcceso {
    override val rol: String = "PREVENCIONISTA"
    override fun puedeRegistrarIncidenciasSeguridad(): Boolean = true
    override fun puedeRevisarReportesSeguridad(): Boolean = true
}

/**
 * Obtiene la política de acceso correspondiente al rol del usuario.
 */
fun obtenerPoliticaAcceso(rol: String): PoliticaAcceso {
    return when (rol.uppercase()) {
        "OPERARIO" -> PoliticaOperario()
        "SUPERVISOR" -> PoliticaSupervisor()
        "ADMINISTRADOR" -> PoliticaAdministrador()
        "PREVENCIONISTA" -> PoliticaPrevencionista()
        else -> throw PermisoInsuficienteException("Rol no reconocido: $rol")
    }
}
