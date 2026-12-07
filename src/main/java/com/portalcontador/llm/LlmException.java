package com.portalcontador.llm;

/** Falha ao obter resposta da IA. A mensagem é segura para mostrar ao usuário. */
public class LlmException extends RuntimeException {

    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
