package com.portalcontador.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configurações da aplicação (prefixo {@code app}). Segredos chegam por variáveis de ambiente,
 * mapeadas em application.yml.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue Auth auth,
        @DefaultValue Llm llm,
        @DefaultValue Coleta coleta) {

    /**
     * Coleta diária de documentos.
     *
     * @param token           segredo que o Cloud Scheduler envia em {@code X-Coleta-Token}; vazio = rota desligada
     * @param diasRetroativos quantos dias para trás a coleta do DOU confere a cada execução
     * @param inlabs          acesso ao INLABS (dados abertos do DOU)
     * @param orgaosDou       prefixos da hierarquia do órgão (campo artCategory) que entram no portal
     * @param feeds           feeds RSS de notícias
     */
    public record Coleta(
            @DefaultValue("") String token,
            @DefaultValue("3") int diasRetroativos,
            @DefaultValue Inlabs inlabs,
            @DefaultValue({"Ministério da Fazenda", "Atos do Poder Legislativo", "Atos do Poder Executivo"})
            java.util.List<String> orgaosDou,
            @DefaultValue java.util.List<Feed> feeds) {
    }

    /**
     * @param secoes edições baixadas por dia (DO1 = seção 1; DO1E = edição extra da seção 1)
     */
    public record Inlabs(
            @DefaultValue("") String email,
            @DefaultValue("") String senha,
            @DefaultValue("https://inlabs.in.gov.br") String url,
            @DefaultValue({"DO1", "DO1E"}) java.util.List<String> secoes) {

        public boolean configurado() {
            return !email.isBlank() && !senha.isBlank();
        }
    }

    /**
     * @param fonte código gravado em documento.fonte (ex.: RFB_NOTICIAS)
     */
    public record Feed(String fonte, String nome, String url) {
    }

    /**
     * Login de usuário único.
     *
     * @param usuario     nome de login
     * @param senha       senha em texto (vem de variável de ambiente / Secret Manager)
     * @param chaveLembrar chave usada para assinar o cookie "lembrar de mim"; trocar a chave desloga todo mundo
     * @param lembrarPor  validade do cookie "lembrar de mim"
     */
    public record Auth(
            @DefaultValue("") String usuario,
            @DefaultValue("") String senha,
            @DefaultValue("") String chaveLembrar,
            @DefaultValue("P30D") Duration lembrarPor) {
    }

    /**
     * @param apiKey    chave da Anthropic; vazia = recursos de IA desligados
     * @param model     modelo usado (ex.: claude-opus-5-5, claude-sonnet-5-5, claude-haiku-5-5)
     * @param maxTokens limite de tokens da resposta
     * @param timeout   tempo máximo de uma chamada
     */
    public record Llm(
            @DefaultValue("") String apiKey,
            @DefaultValue("claude-opus-5-5") String model,
            @DefaultValue("16000") long maxTokens,
            @DefaultValue("PT120S") Duration timeout) {

        public boolean habilitado() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
