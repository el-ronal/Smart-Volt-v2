package com.smartvolt.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DocumentacionApi {

    @Bean
    OpenAPI smartVoltOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Smart-Volt API")
                        .version("1.0.0")
                        .description("API REST para administrar usuarios y faenas, y registrar asistencia."))
                .components(new Components()
                        .addSecuritySchemes("basicAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("basic")
                                .description("ID y contraseña de un usuario Smart-Volt."))
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("token")
                                .description("Token devuelto por POST /api/sesion.")));
    }
}
