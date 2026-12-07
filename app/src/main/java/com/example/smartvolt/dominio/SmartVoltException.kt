package com.example.smartvolt.dominio

/**
 * Excepción base de dominio para errores controlados de Smart-Volt.
 */
sealed class SmartVoltException(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause)

class CredencialesInvalidasException(
    mensaje: String = "Credenciales inválidas."
) : SmartVoltException(mensaje)

class PermisoInsuficienteException(
    mensaje: String = "No cuentas con permisos para realizar esta acción."
) : SmartVoltException(mensaje)

class CoordenadasInvalidasException(
    mensaje: String = "Las coordenadas ingresadas están fuera de rango."
) : SmartVoltException(mensaje)

class SincronizacionException(
    mensaje: String = "No fue posible sincronizar con el servidor.",
    causa: Throwable? = null
) : SmartVoltException(mensaje, causa)

class ValidacionFormularioException(
    mensaje: String
) : SmartVoltException(mensaje)
