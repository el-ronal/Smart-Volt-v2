package com.example.smartvolt.datos.remoto

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

internal interface ApiDirectorio {
    @POST("api/sesion")
    suspend fun iniciar(@Header("Authorization") auth: String): Response<SesionDirectorio>

    @GET("api/usuarios")
    suspend fun listarUsuarios(@Header("Authorization") auth: String): Response<List<UsuarioDirectorio>>

    @GET("api/faenas")
    suspend fun listarFaenas(@Header("Authorization") auth: String): Response<List<FaenaDirectorio>>

    @GET("api/directorio")
    suspend fun consultar(@Header("Authorization") auth: String): Response<Directorio>

    @POST("api/admin/usuarios")
    suspend fun crearUsuario(@Header("Authorization") auth: String, @Body usuario: UsuarioNuevo): Response<Directorio>

    @PUT("api/admin/usuarios/{id}")
    suspend fun editarUsuario(@Header("Authorization") auth: String, @Path("id") id: String, @Body datos: DatosUsuario): Response<Directorio>

    @PUT("api/admin/usuarios/{id}/estado")
    suspend fun estadoUsuario(@Header("Authorization") auth: String, @Path("id") id: String, @Body estado: Estado): Response<Directorio>

    @DELETE("api/admin/usuarios/{id}")
    suspend fun archivarUsuario(@Header("Authorization") auth: String, @Path("id") id: String): Response<Directorio>

    @PUT("api/admin/usuarios/{id}/faena")
    suspend fun asignarFaena(@Header("Authorization") auth: String, @Path("id") id: String, @Body asignacion: AsignarFaena): Response<Directorio>

    @POST("api/admin/faenas")
    suspend fun crearFaena(@Header("Authorization") auth: String, @Body faena: FaenaNueva): Response<Directorio>

    @PUT("api/admin/faenas/{id}")
    suspend fun editarFaena(@Header("Authorization") auth: String, @Path("id") id: Long, @Body datos: DatosFaena): Response<Directorio>

    @DELETE("api/admin/faenas/{id}")
    suspend fun archivarFaena(@Header("Authorization") auth: String, @Path("id") id: Long): Response<Directorio>

    @PUT("api/admin/faenas/{id}/estado")
    suspend fun estadoFaena(@Header("Authorization") auth: String, @Path("id") id: Long, @Body estado: Estado): Response<Directorio>
}

internal data class SesionDirectorio(
    @SerializedName("token") val token: String,
    @SerializedName("directorio") val directorio: Directorio
)

internal data class Directorio(
    @SerializedName("usuarioId") val usuarioId: String,
    @SerializedName("rol") val rol: String,
    @SerializedName("usuarios") val usuarios: List<UsuarioDirectorio>,
    @SerializedName("faenas") val faenas: List<FaenaDirectorio>
)

internal data class UsuarioDirectorio(
    @SerializedName("id") val id: String,
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("cargo") val cargo: String,
    @SerializedName("rol") val rol: String,
    @SerializedName("activo") val activo: Boolean,
    @SerializedName("archivado") val archivado: Boolean,
    @SerializedName("supervisorId") val supervisorId: String?,
    @SerializedName("faenaId") val faenaId: Long?,
    @SerializedName("asignadaDesde") val asignadaDesde: Long?
)

internal data class FaenaDirectorio(
    @SerializedName("id") val id: Long,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("ubicacion") val ubicacion: String,
    @SerializedName("descripcion") val descripcion: String,
    @SerializedName("fechaInicio") val fechaInicio: String,
    @SerializedName("fechaTermino") val fechaTermino: String,
    @SerializedName("activa") val activa: Boolean,
    @SerializedName("latitud") val latitud: Double?,
    @SerializedName("longitud") val longitud: Double?
)

internal data class UsuarioNuevo(
    @SerializedName("id") val id: String,
    @SerializedName("clave") val clave: String,
    @SerializedName("datos") val datos: DatosUsuario
)

internal data class DatosUsuario(
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("cargo") val cargo: String,
    @SerializedName("rol") val rol: String,
    @SerializedName("supervisorId") val supervisorId: String?
)

internal data class FaenaNueva(@SerializedName("uuid") val uuid: String, @SerializedName("datos") val datos: DatosFaena)

internal data class DatosFaena(
    @SerializedName("nombre") val nombre: String,
    @SerializedName("ubicacion") val ubicacion: String,
    @SerializedName("descripcion") val descripcion: String,
    @SerializedName("fechaInicio") val fechaInicio: String,
    @SerializedName("fechaTermino") val fechaTermino: String,
    @SerializedName("latitud") val latitud: Double?,
    @SerializedName("longitud") val longitud: Double?
)

internal data class Estado(@SerializedName("activo") val activo: Boolean)
internal data class AsignarFaena(@SerializedName("faenaId") val faenaId: Long?)

