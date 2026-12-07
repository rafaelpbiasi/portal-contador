package com.portalcontador.web;

import java.security.Principal;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.portalcontador.config.AppProperties;

@RestController
@RequestMapping("/api")
public class ContaController {

    private final AppProperties properties;

    public ContaController(AppProperties properties) {
        this.properties = properties;
    }

    /** Sem login responde 401 (o frontend usa isso para decidir se mostra a tela de login). */
    @GetMapping("/me")
    public Map<String, Object> me(Principal principal) {
        AppProperties.Llm llm = properties.llm();
        return Map.of(
                "usuario", principal.getName(),
                "iaHabilitada", llm.habilitado(),
                "modelo", llm.model());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
