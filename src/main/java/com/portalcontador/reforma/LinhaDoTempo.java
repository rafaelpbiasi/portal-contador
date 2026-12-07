package com.portalcontador.reforma;

import java.time.LocalDate;
import java.util.List;

/** Linha do tempo da reforma tributária (conteúdo em resources/reforma/linha-do-tempo.json). */
public record LinhaDoTempo(LocalDate atualizadoEm, boolean revisado, String aviso, List<Marco> marcos,
        List<LinhaQuadro> quadroPorAno) {

    public record Marco(String id, LocalDate data, String titulo, String descricao, List<String> tributos,
            String tipo, List<Fonte> fontes) {
    }

    public record Fonte(String titulo, String url) {
    }

    public record LinhaQuadro(String ano, String cbs, String ibs, String pisCofins, String ipi, String icmsIss) {
    }
}
