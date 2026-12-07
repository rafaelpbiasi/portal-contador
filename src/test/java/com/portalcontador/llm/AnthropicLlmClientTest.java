package com.portalcontador.llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnthropicLlmClientTest {

    @Test
    void fallbackSoNosModelosQueAceitam() {
        assertThat(AnthropicLlmClient.aceitaFallback("claude-opus-5-5")).isTrue();
        assertThat(AnthropicLlmClient.aceitaFallback("claude-sonnet-5-5")).isTrue();
        assertThat(AnthropicLlmClient.aceitaFallback("claude-opus-5")).isTrue();
        assertThat(AnthropicLlmClient.aceitaFallback("claude-haiku-5-5")).isFalse();
        assertThat(AnthropicLlmClient.aceitaFallback("claude-opus-4-8")).isFalse();
    }
}
