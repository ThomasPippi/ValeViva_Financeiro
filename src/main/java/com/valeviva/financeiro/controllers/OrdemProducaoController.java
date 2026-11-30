package com.valeviva.financeiro.controllers;

import com.valeviva.financeiro.dto.CadastroOrdemProducao;
import com.valeviva.financeiro.dto.ListaOrdemProducao;
import com.valeviva.financeiro.model.OrdemProducao;
import com.valeviva.financeiro.model.Produto;
import com.valeviva.financeiro.repository.OrdemProducaoRepository;
import com.valeviva.financeiro.repository.ProdutoRepository;
import com.valeviva.financeiro.service.OrdemProducaoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/ordens-producao")
public class OrdemProducaoController {

    @Autowired
    private OrdemProducaoRepository repository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private OrdemProducaoService ordemProducaoService;

    @PostMapping
    @Transactional
    public ResponseEntity<?> criar(@RequestBody @Valid CadastroOrdemProducao dto) {
        Produto produto = produtoRepository.findById(dto.produtoId())
                .orElse(null);

        if (produto == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Produto não encontrado.");
        }

        OrdemProducao op = new OrdemProducao(produto, dto.quantidade());
        op.setPrazo(dto.prazo());
        op.setPrioridade(dto.prioridade());
        OrdemProducao novaOp = repository.save(op);

        return ResponseEntity.status(HttpStatus.CREATED).body(new ListaOrdemProducao(novaOp));
    }

    @GetMapping
    public ResponseEntity<List<ListaOrdemProducao>> listar() {
        List<ListaOrdemProducao> lista = repository.findAll().stream().map(ListaOrdemProducao::new).toList();
        return ResponseEntity.ok(lista);
    }

    // Detalhe com a verificação de materiais pela BOM (só leitura)
    @GetMapping("/{id}")
    public ResponseEntity<?> detalhar(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(ordemProducaoService.detalhar(id));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getReason());
        }
    }

    @PostMapping("/{id}/confirmar-materiais")
    public ResponseEntity<?> confirmarMateriais(@PathVariable Long id) {
        // devolve a mensagem no corpo (o Spring omite o "reason" por padrão)
        try {
            return ResponseEntity.ok(ordemProducaoService.confirmarMateriais(id));
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getReason());
        }
    }
}
