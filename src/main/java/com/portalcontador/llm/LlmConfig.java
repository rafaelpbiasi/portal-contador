package com.portalcontador.llm;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.portalcontador.config.AppProperties;

@Configuration
public class LlmConfig {

    /** Com ANTHROPIC_API_KEY usa a Anthropic; sem ela, os recursos de IA respondem "desligado". */
    @Bean
    LlmClient llmClient(AppProperties properties) {
        AppProperties.Llm llm = properties.llm();
        if (llm.habilitado()) {
            return new AnthropicLlmClient(llm);
        }
        return (instrucoes, mensagem, schema) -> {
            throw new IaIndisponivelException();
        };
    }
}
