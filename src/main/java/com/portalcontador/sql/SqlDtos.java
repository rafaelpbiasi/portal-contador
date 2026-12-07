package com.portalcontador.sql;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Tipos de entrada e saída da aba SQL. */
public final class SqlDtos {

    private SqlDtos() {
    }

    public static final int MAX_CARACTERES = 30_000;

    public record GerarRequest(
            @Size(max = MAX_CARACTERES, message = "O esquema passou de 30 mil caracteres.") String esquema,
            @NotBlank(message = "Descreva o que o script deve retornar.")
            @Size(max = 5_000, message = "O pedido passou de 5 mil caracteres.") String pedido,
            String dialeto) {
    }

    public record GerarResponse(String sql, String explicacao, List<String> suposicoes, List<String> avisos) {
    }

    public record ExplicarRequest(
            @NotBlank(message = "Cole o script a explicar.")
            @Size(max = MAX_CARACTERES, message = "O script passou de 30 mil caracteres.") String script,
            String dialeto) {
    }

    public record Passo(String trecho, String explicacao) {
    }

    public record ExplicarResponse(String resumo, List<String> tabelas, List<Passo> passos, List<String> riscos,
            List<String> melhorias) {
    }
}
