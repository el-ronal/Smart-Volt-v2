package com.smartvolt.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Objetos JSON de inicio de sesión, usuarios, faenas y directorio. */
public final class DirectorioDtos {
    private DirectorioDtos() {}

    public enum Rol { ADMINISTRADOR, SUPERVISOR, OPERARIO }

    public record UsuarioNuevo(@NotBlank @Size(max = 40) String id,
                               @NotBlank @Size(min = 6, max = 72) String clave,
                               @NotNull @Valid DatosUsuario datos) {}

    public record DatosUsuario(@NotBlank @Size(max = 150) String nombreCompleto,
                               @NotBlank @Size(max = 120) String cargo,
                               @NotNull Rol rol,
                               @Size(max = 40) String supervisorId) {}

    public record FaenaNueva(@NotNull UUID uuid, @NotNull @Valid DatosFaena datos) {}

    public record DatosFaena(@NotBlank @Size(max = 120) String nombre,
                             @NotBlank @Size(max = 180) String ubicacion,
                             @NotNull @Size(max = 2000) String descripcion,
                             @NotNull @Size(max = 30) String fechaInicio,
                             @NotNull @Size(max = 30) String fechaTermino,
                             Double latitud,
                             Double longitud) {}

    public record Estado(@NotNull Boolean activo) {}
    public record AsignarFaena(@Positive Long faenaId) {}
    public record Cuenta(String rol, boolean activo, String supervisorId) {}
    public record InicioSesion(String token, Directorio directorio) {}
    public record Directorio(String usuarioId, String rol, List<UsuarioDirectorio> usuarios,
                             List<FaenaDirectorio> faenas) {}
    public record UsuarioDirectorio(String id, String nombreCompleto, String cargo, String rol,
                                    boolean activo, boolean archivado, String supervisorId,
                                    Long faenaId, Long asignadaDesde) {}
    public record FaenaDirectorio(long id, String nombre, String ubicacion, String descripcion,
                                 String fechaInicio, String fechaTermino, boolean activa,
                                 Double latitud, Double longitud) {}
}
