package com.smartvolt.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Objetos JSON para registrar marcaciones y consultar el historial. */
public final class MarcacionDtos {
    private MarcacionDtos() {}

    public enum Tipo { ENTRADA, SALIDA }

    public record Solicitud(@NotNull UUID uuid, @NotNull @Positive Long faenaId,
                            @NotNull Tipo tipo, @NotNull @Positive Long fechaHora,
                            @NotNull @Positive Long jornada,
                            @NotBlank @Size(max = 40) String metodoRegistro) {}

    public record Marcacion(UUID uuid, String usuarioId, long faenaId, Tipo tipo,
                            long fechaHora, long jornada, String metodoRegistro,
                            long recibidaEn) {}
}
