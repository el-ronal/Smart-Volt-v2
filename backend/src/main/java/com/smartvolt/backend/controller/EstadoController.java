package com.smartvolt.backend.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EstadoController {
    @GetMapping("/api/health")
    public Map<String, String> estado() {
        return Map.of("status", "UP");
    }
}
