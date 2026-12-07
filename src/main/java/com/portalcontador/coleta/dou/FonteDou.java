package com.portalcontador.coleta.dou;

import java.io.IOException;
import java.time.LocalDate;

/** De onde vêm os ZIPs diários do DOU. A implementação real é o {@link InlabsCliente}. */
public interface FonteDou {

    boolean configurada();

    /** Abre uma sessão (login), se a fonte precisar. Chamado uma vez por coleta. */
    Sessao abrir() throws IOException;

    interface Sessao {

        /**
         * Baixa a edição e entrega o ZIP ao leitor.
         *
         * @return false se não houve edição nessa data/seção (fim de semana, feriado, sem edição extra)
         */
        boolean baixar(LocalDate data, String secao, LeitorZip leitor) throws IOException;
    }

    @FunctionalInterface
    interface LeitorZip {
        void ler(java.io.InputStream zip) throws IOException;
    }
}
