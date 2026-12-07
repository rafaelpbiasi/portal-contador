package com.portalcontador.documento;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.portalcontador.documento.DocumentoRepository.Detalhe;
import com.portalcontador.documento.DocumentoRepository.Filtro;
import com.portalcontador.documento.DocumentoRepository.Pagina;
import com.portalcontador.documento.DocumentoRepository.Resumo;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    static final int TAMANHO_PAGINA = 20;

    private final DocumentoRepository repo;

    public DocumentoController(DocumentoRepository repo) {
        this.repo = repo;
    }

    /**
     * Busca. O termo aceita a sintaxe de busca web: palavras soltas (todas precisam aparecer),
     * "frase exata", OR e -palavra para excluir. Acentos são ignorados.
     */
    @GetMapping
    public Pagina<Resumo> buscar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String fonte,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(defaultValue = "0") int pagina) {
        if (q != null && q.length() > 300) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Busca longa demais.");
        }
        return repo.buscar(new Filtro(q, fonte, tipo, de, ate), Math.max(0, Math.min(pagina, 500)), TAMANHO_PAGINA);
    }

    @GetMapping("/tipos")
    public List<String> tipos() {
        return repo.tipos();
    }

    @GetMapping("/{id}")
    public Detalhe porId(@PathVariable long id) {
        return repo.porId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Documento não encontrado."));
    }
}
