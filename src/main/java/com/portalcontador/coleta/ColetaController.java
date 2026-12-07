package com.portalcontador.coleta;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.portalcontador.coleta.dou.FonteDou;
import com.portalcontador.config.AppProperties;
import com.portalcontador.documento.DocumentoRepository;

@RestController
@RequestMapping("/api/coleta")
public class ColetaController {

    /** Rota chamada pelo Cloud Scheduler. Fica fora do login: a proteção é o token. */
    public static final String ROTA_AGENDADA = "/api/coleta/agendada";

    private final ColetaService service;
    private final ColetaRepository coletas;
    private final DocumentoRepository documentos;
    private final FonteDou fonteDou;
    private final AppProperties.Coleta config;

    public ColetaController(ColetaService service, ColetaRepository coletas, DocumentoRepository documentos,
            FonteDou fonteDou, AppProperties properties) {
        this.service = service;
        this.coletas = coletas;
        this.documentos = documentos;
        this.fonteDou = fonteDou;
        this.config = properties.coleta();
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "douConfigurado", fonteDou.configurada(),
                "orgaosDou", config.orgaosDou(),
                "feeds", config.feeds(),
                "totais", documentos.contarPorFonte(),
                "ultimas", coletas.ultimas(15));
    }

    /** Coleta pedida pela tela (usuário logado). */
    @PostMapping("/executar")
    public ColetaService.Resumo executar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde) {
        return service.executar(desde);
    }

    /** Coleta disparada pelo Cloud Scheduler, com o cabeçalho X-Coleta-Token. */
    @PostMapping("/agendada")
    public ResponseEntity<?> agendada(@RequestHeader(name = "X-Coleta-Token", required = false) String token) {
        if (config.token().isBlank() || token == null || !iguais(token, config.token())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("erro", "Token inválido."));
        }
        return ResponseEntity.ok(service.executar(null));
    }

    private static boolean iguais(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
