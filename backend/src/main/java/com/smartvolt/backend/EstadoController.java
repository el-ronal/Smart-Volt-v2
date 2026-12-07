package com.smartvolt.backend;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class EstadoController {
    @GetMapping("/api/health")
    Map<String, String> estado() {
        return Map.of("status", "UP");
    }
}
