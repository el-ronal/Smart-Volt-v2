package com.example.smartvolt.datos.remoto

import com.example.smartvolt.BuildConfig
import com.google.gson.annotations.SerializedName
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

internal interface ApiAsistencia {
    @POST("api/marcaciones")
    suspend fun registrar(
        @Header("Authorization") autorizacion: String,
        @Body marcacion: MarcacionRemota
    ): Response<ConfirmacionMarcacion>
}

internal object ServidorAsistencia {
    val retrofit: Retrofit? by lazy {
        BuildConfig.ASISTENCIA_API_URL.takeIf { it.isNotEmpty() }?.let { url ->
            val cliente = OkHttpClient.Builder()
                .callTimeout(15, TimeUnit.SECONDS)
                .followRedirects(false)
                .build()
            Retrofit.Builder()
                .baseUrl(url)
                .client(cliente)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
    }
    val api: ApiAsistencia? by lazy { retrofit?.create(ApiAsistencia::class.java) }
}

internal data class MarcacionRemota(
    @SerializedName("uuid") val uuid: String,
    @SerializedName("faenaId") val faenaId: Long,
    @SerializedName("tipo") val tipo: String,
    @SerializedName("fechaHora") val fechaHora: Long,
    @SerializedName("jornada") val jornada: Long,
    @SerializedName("metodoRegistro") val metodoRegistro: String
)

internal data class ConfirmacionMarcacion(
    @SerializedName("uuid") val uuid: String?,
    @SerializedName("usuarioId") val usuarioId: String?,
    @SerializedName("faenaId") val faenaId: Long?,
    @SerializedName("tipo") val tipo: String?,
    @SerializedName("fechaHora") val fechaHora: Long?,
    @SerializedName("jornada") val jornada: Long?,
    @SerializedName("metodoRegistro") val metodoRegistro: String?
) {
    fun coincide(usuario: String, solicitud: MarcacionRemota): Boolean =
        uuid == solicitud.uuid && usuarioId == usuario && faenaId == solicitud.faenaId &&
            tipo == solicitud.tipo && fechaHora == solicitud.fechaHora && jornada == solicitud.jornada &&
            metodoRegistro == solicitud.metodoRegistro
}
