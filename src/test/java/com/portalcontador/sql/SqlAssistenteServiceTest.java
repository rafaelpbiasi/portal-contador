package com.portalcontador.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portalcontador.llm.LlmClient;
import com.portalcontador.llm.LlmException;

class SqlAssistenteServiceTest {

    /** LlmClient falso: guarda o que recebeu e devolve uma resposta fixa. */
    static class LlmFalso implements LlmClient {
        final List<String> instrucoes = new ArrayList<>();
        final List<String> mensagens = new ArrayList<>();
        String resposta;

        LlmFalso(String resposta) {
            this.resposta = resposta;
        }

        @Override
        public String completarJson(String instrucoes, String mensagem, Map<String, Object> jsonSchema) {
            this.instrucoes.add(instrucoes);
            this.mensagens.add(mensagem);
            return resposta;
        }
    }

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void gerarMontaPedidoComEsquemaEDialetoELimpaResposta() {
        LlmFalso llm = new LlmFalso("""
                {"sql":"  SELECT 1  ","explicacao":" ok ","suposicoes":["", "x"],"avisos":[]}""");
        var r = new SqlAssistenteService(llm, json).gerar("CREATE TABLE t (id int)", "conte linhas", "mysql");

        assertThat(r.sql()).isEqualTo("SELECT 1");
        assertThat(r.explicacao()).isEqualTo("ok");
        assertThat(r.suposicoes()).containsExactly("x");
        assertThat(llm.instrucoes.get(0)).contains("dialeto MySQL");
        assertThat(llm.mensagens.get(0)).contains("CREATE TABLE t (id int)").contains("conte linhas");
    }

    @Test
    void gerarSemEsquemaAvisaNaMensagem() {
        LlmFalso llm = new LlmFalso("{\"sql\":\"SELECT 1\",\"explicacao\":\"\",\"suposicoes\":[],\"avisos\":[]}");
        new SqlAssistenteService(llm, json).gerar(null, "algo", null);
        assertThat(llm.mensagens.get(0)).contains("(não informado)");
        assertThat(llm.instrucoes.get(0)).contains("dialeto PostgreSQL");
    }

    @Test
    void gerarSemSqlNaRespostaEhErro() {
        LlmFalso llm = new LlmFalso("{\"sql\":\" \",\"explicacao\":\"\",\"suposicoes\":[],\"avisos\":[]}");
        assertThatThrownBy(() -> new SqlAssistenteService(llm, json).gerar("", "algo", null))
                .isInstanceOf(LlmException.class);
    }

    @Test
    void respostaQueNaoEhJsonViraErroLegivel() {
        LlmFalso llm = new LlmFalso("não sou json");
        assertThatThrownBy(() -> new SqlAssistenteService(llm, json).explicar("select 1", null))
                .isInstanceOf(LlmException.class)
                .hasMessageContaining("formato inesperado");
    }

    @Test
    void explicarDevolvePassos() {
        LlmFalso llm = new LlmFalso("""
                {"resumo":"Conta","tabelas":["t"],"passos":[{"trecho":"SELECT","explicacao":"lê"}],
                 "riscos":[],"melhorias":["índice"]}""");
        var r = new SqlAssistenteService(llm, json).explicar("SELECT count(*) FROM t", "Oracle");
        assertThat(r.passos()).hasSize(1);
        assertThat(r.melhorias()).containsExactly("índice");
        assertThat(llm.instrucoes.get(0)).contains("dialeto Oracle");
    }

    @Test
    void dialetoDesconhecidoViraPadrao() {
        assertThat(SqlAssistenteService.normalizarDialeto("cobol")).isEqualTo("PostgreSQL");
        assertThat(SqlAssistenteService.normalizarDialeto(" sql server ")).isEqualTo("SQL Server");
    }
}
