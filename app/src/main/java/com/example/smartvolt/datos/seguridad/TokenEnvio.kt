package com.example.smartvolt.datos.seguridad

import com.example.smartvolt.datos.remoto.GestorModoConexion
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object TokenEnvio {
    private const val ALIAS = "smartvolt-token-envio"
    private val archivo = "smartvolt_railway_sesiones_${GestorModoConexion.claveServidor}"
    private const val CIFRADO = "AES/GCM/NoPadding"

    @Synchronized
    fun guardar(contexto: Context, usuario: String, token: String) {
        val cifrador = Cipher.getInstance(CIFRADO)
        cifrador.init(Cipher.ENCRYPT_MODE, clave(crear = true))
        cifrador.updateAAD(usuario.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cifrador.iv, Base64.NO_WRAP)
        val datos = Base64.encodeToString(cifrador.doFinal(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        contexto.getSharedPreferences(archivo, Context.MODE_PRIVATE).edit()
            .putString(usuario, "$iv:$datos").apply()
    }

    @Synchronized
    fun leer(contexto: Context, usuario: String): String? {
        val valor = contexto.getSharedPreferences(archivo, Context.MODE_PRIVATE)
            .getString(usuario, null) ?: return null
        return runCatching {
            val (iv, datos) = valor.split(':', limit = 2)
            val cifrador = Cipher.getInstance(CIFRADO)
            cifrador.init(Cipher.DECRYPT_MODE, clave(crear = false),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            cifrador.updateAAD(usuario.toByteArray(Charsets.UTF_8))
            cifrador.doFinal(Base64.decode(datos, Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun eliminarSiCoincide(contexto: Context, usuario: String, token: String) {
        if (leer(contexto, usuario) == token) {
            contexto.getSharedPreferences(archivo, Context.MODE_PRIVATE).edit()
                .remove(usuario).apply()
        }
    }

    private fun clave(crear: Boolean): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existente = almacen.getKey(ALIAS, null) as? SecretKey
        if (existente != null) return existente
        check(crear) { "La clave de la sesión ya no está disponible." }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(KeyGenParameterSpec.Builder(
            ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return generador.generateKey()
    }
}
