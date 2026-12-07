package com.portalcontador.sql;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.portalcontador.sql.SqlDtos.ExplicarRequest;
import com.portalcontador.sql.SqlDtos.ExplicarResponse;
import com.portalcontador.sql.SqlDtos.GerarRequest;
import com.portalcontador.sql.SqlDtos.GerarResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/sql")
public class SqlController {

    private final SqlAssistenteService service;

    public SqlController(SqlAssistenteService service) {
        this.service = service;
    }

    @GetMapping("/dialetos")
    public Map<String, Object> dialetos() {
        return Map.of("dialetos", List.copyOf(new java.util.TreeSet<>(SqlAssistenteService.DIALETOS)),
                "padrao", SqlAssistenteService.DIALETO_PADRAO);
    }

    @PostMapping("/gerar")
    public GerarResponse gerar(@Valid @RequestBody GerarRequest req) {
        return service.gerar(req.esquema(), req.pedido(), req.dialeto());
    }

    @PostMapping("/explicar")
    public ExplicarResponse explicar(@Valid @RequestBody ExplicarRequest req) {
        return service.explicar(req.script(), req.dialeto());
    }
}
