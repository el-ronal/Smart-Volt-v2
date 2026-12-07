package com.smartvolt.backend.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Cuentas y faenas de demostración solo para el perfil local. */
@Configuration
@Profile("local & !postgres & !prod")
public class DatosLocales {

    @Bean
    ApplicationRunner cargarDemostracion(JdbcClient jdbc, PasswordEncoder passwords) {
        return args -> {
            faena(jdbc, 1, "DUOC PADRE ALONSO DE OVALLE", -33.446327, -70.657515);
            faena(jdbc, 2, "PLAZA CONSTITUCION", -33.441754, -70.654102);
            usuario(jdbc, passwords, "AD-001", "Administrador SmartVolt", "Administrador del sistema", "ADMINISTRADOR", null);
            usuario(jdbc, passwords, "SU-001", "Sol Isla", "Supervisor faena", "SUPERVISOR", null);
            usuario(jdbc, passwords, "OP-001", "Juan Pérez", "Operador", "OPERARIO", "SU-001");
        };
    }

    private void faena(JdbcClient jdbc, long id, String nombre, double latitud, double longitud) {
        jdbc.sql("INSERT INTO faenas (id, nombre) VALUES (:id, :nombre) ON CONFLICT DO NOTHING")
                .param("id", id).param("nombre", nombre).update();
        jdbc.sql("""
                UPDATE faenas SET ubicacion = 'Santiago',
                    descripcion = 'Faena inicial para pruebas de asistencia', latitud = :lat, longitud = :lon
                WHERE id = :id AND ubicacion = ''
                """).param("id", id).param("lat", latitud).param("lon", longitud).update();
    }

    private void usuario(JdbcClient jdbc, PasswordEncoder passwords, String id, String nombre,
                         String cargo, String rol, String supervisor) {
        jdbc.sql("""
                INSERT INTO usuarios (id, contrasena_hash, rol)
                VALUES (:id, :hash, :rol) ON CONFLICT DO NOTHING
                """).param("id", id).param("hash", passwords.encode("123456")).param("rol", rol).update();
        jdbc.sql("""
                UPDATE usuarios SET nombre_completo = :nombre, cargo = :cargo, supervisor_id = :supervisor
                WHERE id = :id AND nombre_completo = ''
                """).param("id", id).param("nombre", nombre).param("cargo", cargo)
                .param("supervisor", supervisor).update();
    }
}
