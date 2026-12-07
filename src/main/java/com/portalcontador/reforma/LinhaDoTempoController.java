package com.portalcontador.reforma;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Comparator;

import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/reforma")
public class LinhaDoTempoController {

    private final LinhaDoTempo linhaDoTempo;

    public LinhaDoTempoController(ObjectMapper json) {
        this.linhaDoTempo = carregar(json);
    }

    @GetMapping("/linha-do-tempo")
    public LinhaDoTempo linhaDoTempo() {
        return linhaDoTempo;
    }

    /** Lê o JSON uma vez na subida e devolve os marcos em ordem de data. */
    static LinhaDoTempo carregar(ObjectMapper json) {
        try (InputStream in = new ClassPathResource("reforma/linha-do-tempo.json").getInputStream()) {
            LinhaDoTempo lido = json.readValue(in, LinhaDoTempo.class);
            return new LinhaDoTempo(lido.atualizadoEm(), lido.revisado(), lido.aviso(),
                    lido.marcos().stream().sorted(Comparator.comparing(LinhaDoTempo.Marco::data)).toList(),
                    lido.quadroPorAno());
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler reforma/linha-do-tempo.json", e);
        }
    }
}
