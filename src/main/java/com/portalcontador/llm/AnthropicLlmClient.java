package com.portalcontador.llm;

import java.util.Map;
import java.util.stream.Collectors;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.portalcontador.config.AppProperties;

/**
 * {@link LlmClient} com a API da Anthropic. Usa structured outputs (JSON Schema), então a resposta já vem
 * em JSON válido; quem chama valida o conteúdo mesmo assim.
 */
public class AnthropicLlmClient implements LlmClient {

    /** Modelos que aceitam o fallback automático do servidor quando um filtro de segurança recusa o pedido. */
    private static final String[] MODELOS_COM_FALLBACK = {
        "claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5"
    };

    private final AnthropicClient client;
    private final AppProperties.Llm config;

    public AnthropicLlmClient(AppProperties.Llm config) {
        this.config = config;
        this.client = AnthropicOkHttpClient.builder()
                .apiKey(config.apiKey())
                .timeout(config.timeout())
                .maxRetries(1)
                .build();
    }

    @Override
    public String completarJson(String instrucoes, String mensagem, Map<String, Object> jsonSchema) {
        JsonOutputFormat.Schema schema = JsonOutputFormat.Schema.builder()
                .putAllAdditionalProperties(jsonSchema.entrySet().stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, e -> JsonValue.from(e.getValue()))))
                .build();

        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(config.model())
                .maxTokens(config.maxTokens())
                .system(instrucoes)
                .outputConfig(OutputConfig.builder()
                        .effort(OutputConfig.Effort.MEDIUM)
                        .format(JsonOutputFormat.builder().schema(schema).build())
                        .build())
                .addUserMessage(mensagem);

        if (aceitaFallback(config.model())) {
            // Se o filtro de segurança recusar um pedido legítimo, o servidor tenta outro modelo sozinho.
            builder.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01");
            builder.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
        }

        Message resposta;
        try {
            resposta = client.messages().create(builder.build());
        } catch (AnthropicException e) {
            throw new LlmException("Falha ao chamar a IA: " + e.getMessage(), e);
        }

        StopReason motivo = resposta.stopReason().orElse(null);
        if (StopReason.REFUSAL.equals(motivo)) {
            throw new LlmException("A IA recusou este pedido. Reformule e tente de novo.");
        }
        if (StopReason.MAX_TOKENS.equals(motivo)) {
            throw new LlmException("A resposta ficou grande demais e foi cortada. Tente um pedido menor.");
        }
        String texto = resposta.content().stream()
                .flatMap(bloco -> bloco.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining());
        if (texto.isBlank()) {
            throw new LlmException("A IA devolveu uma resposta vazia.");
        }
        return texto;
    }

    static boolean aceitaFallback(String modelo) {
        for (String prefixo : MODELOS_COM_FALLBACK) {
            if (modelo.equals(prefixo) || modelo.startsWith(prefixo + "-")) {
                return true;
            }
        }
        return false;
    }
}
