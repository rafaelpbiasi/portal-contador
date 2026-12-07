package com.portalcontador.web;

import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.portalcontador.llm.IaIndisponivelException;
import com.portalcontador.llm.LlmException;

/** Converte erros em {@code {"erro": "..."}} com mensagem legível para a tela. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(IaIndisponivelException.class)
    ResponseEntity<Map<String, String>> iaIndisponivel(IaIndisponivelException e) {
        return erro(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(LlmException.class)
    ResponseEntity<Map<String, String>> falhaIa(LlmException e) {
        log.warn("Falha na IA: {}", e.getMessage(), e.getCause());
        return erro(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> invalido(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getDefaultMessage())
                .collect(Collectors.joining(" "));
        return erro(HttpStatus.BAD_REQUEST, msg);
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    ResponseEntity<Map<String, String>> status(org.springframework.web.server.ResponseStatusException e) {
        String msg = e.getReason() != null ? e.getReason() : "Erro " + e.getStatusCode().value();
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("erro", msg));
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, String>> tipoInvalido(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e) {
        return erro(HttpStatus.BAD_REQUEST, "Valor inválido em " + e.getName() + ".");
    }

    private static ResponseEntity<Map<String, String>> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(Map.of("erro", mensagem));
    }
}
