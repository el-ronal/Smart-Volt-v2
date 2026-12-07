package com.example.smartvolt.datos.local

import com.example.smartvolt.datos.remoto.ModoConexion
import com.example.smartvolt.datos.remoto.GestorModoConexion


import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.smartvolt.datos.local.dao.AsistenciaDAO
import com.example.smartvolt.datos.local.dao.FaenaDAO
import com.example.smartvolt.datos.local.dao.IncidenciaDAO
import com.example.smartvolt.datos.local.dao.NotificacionDAO
import com.example.smartvolt.datos.local.dao.RegistroActividadDAO
import com.example.smartvolt.datos.local.dao.UsuarioDAO
import com.example.smartvolt.modelo.AsignacionFaena
import com.example.smartvolt.modelo.Asistencia
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.modelo.Incidencia
import com.example.smartvolt.modelo.IncidenciaAsistencia
import com.example.smartvolt.modelo.Notificacion
import com.example.smartvolt.modelo.RegistroActividad
import com.example.smartvolt.modelo.Usuario

@Database(
    entities = [
        Usuario::class,
        Asistencia::class,
        Faena::class,
        AsignacionFaena::class,
        IncidenciaAsistencia::class,
        Notificacion::class,
        Incidencia::class,
        RegistroActividad::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDataBase : RoomDatabase() {

    abstract fun usuarioDAO(): UsuarioDAO

    abstract fun asistenciaDAO(): AsistenciaDAO

    abstract fun faenaDAO(): FaenaDAO

    abstract fun notificacionDAO(): NotificacionDAO

    abstract fun incidenciaDAO(): IncidenciaDAO

    abstract fun registroActividadDAO(): RegistroActividadDAO

    companion object {

        private val instancias = mutableMapOf<ModoConexion, AppDataBase>()

        private val DATOS_INICIALES = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                FaenasIniciales.insertar(db)
                UsuariosIniciales.insertar(db)
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notificaciones` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `destinatarioId` TEXT NOT NULL,
                        `titulo` TEXT NOT NULL,
                        `mensaje` TEXT NOT NULL,
                        `fechaCreacion` INTEGER NOT NULL,
                        `leida` INTEGER NOT NULL,
                        `tipo` TEXT NOT NULL,
                        FOREIGN KEY(`destinatarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notificaciones_destinatarioId` ON `notificaciones` (`destinatarioId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notificaciones_leida` ON `notificaciones` (`leida`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `incidencias_seguridad` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `faenaId` INTEGER NOT NULL,
                        `reportadaPor` TEXT NOT NULL,
                        `titulo` TEXT NOT NULL,
                        `descripcion` TEXT NOT NULL,
                        `gravedad` TEXT NOT NULL,
                        `estado` TEXT NOT NULL,
                        `fechaCreacion` INTEGER NOT NULL,
                        `latitud` REAL,
                        `longitud` REAL,
                        FOREIGN KEY(`faenaId`) REFERENCES `faenas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`reportadaPor`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_incidencias_seguridad_faenaId` ON `incidencias_seguridad` (`faenaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_incidencias_seguridad_reportadaPor` ON `incidencias_seguridad` (`reportadaPor`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_incidencias_seguridad_estado` ON `incidencias_seguridad` (`estado`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `registros_actividad` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `usuarioId` TEXT NOT NULL,
                        `accion` TEXT NOT NULL,
                        `entidad` TEXT NOT NULL,
                        `entidadId` TEXT NOT NULL,
                        `fechaHora` INTEGER NOT NULL,
                        `detalle` TEXT NOT NULL,
                        FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_registros_actividad_usuarioId` ON `registros_actividad` (`usuarioId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_registros_actividad_entidad` ON `registros_actividad` (`entidad`)")
            }
        }

        @Synchronized
        fun obtenerBaseDatos(
            context: Context,
            modo: ModoConexion = GestorModoConexion.obtenerModo(context)
        ): AppDataBase = instancias.getOrPut(modo) {
            val local = modo == ModoConexion.LOCAL
            val nombre = if (local) "smart_volt_local.db" else "smart_volt_railway_${GestorModoConexion.claveServidor}.db"
            Room.databaseBuilder(context.applicationContext, AppDataBase::class.java, nombre)
                .addMigrations(MIGRATION_1_2)
                .apply { if (local) addCallback(DATOS_INICIALES) }
                .build()
        }
    }
}
