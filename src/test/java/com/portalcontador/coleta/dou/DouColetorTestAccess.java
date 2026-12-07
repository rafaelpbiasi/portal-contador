package com.portalcontador.coleta.dou;

import java.time.LocalDate;

import com.portalcontador.documento.Documento;

/** Dá aos testes de outros pacotes acesso ao mapeamento do DouColetor. */
public final class DouColetorTestAccess {

    private DouColetorTestAccess() {
    }

    public static Documento paraDocumento(DouArtigo a) {
        return DouColetor.paraDocumento(a, LocalDate.of(2026, 12, 7), "DO1");
    }
}
