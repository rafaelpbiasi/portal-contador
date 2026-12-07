package com.portalcontador.llm;

/** Lançada quando um recurso de IA é usado sem ANTHROPIC_API_KEY configurada. */
public class IaIndisponivelException extends RuntimeException {

    public IaIndisponivelException() {
        super("Recursos de IA desligados: configure a variável ANTHROPIC_API_KEY.");
    }
}
