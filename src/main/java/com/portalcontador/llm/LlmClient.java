package com.portalcontador.llm;

import java.util.Map;

/** Provedor de IA. Troque a implementação para usar outro fornecedor (ex.: Ollama local). */
public interface LlmClient {

    /**
     * Envia instruções + mensagem e devolve a resposta como texto JSON aderente a {@code jsonSchema}.
     * Quem chama continua responsável por validar o conteúdo.
     *
     * @throws LlmException em falha de rede, timeout, recusa ou resposta vazia
     */
    String completarJson(String instrucoes, String mensagem, Map<String, Object> jsonSchema);
}
