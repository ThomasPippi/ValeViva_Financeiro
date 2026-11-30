package com.valeviva.financeiro.controllers;

import com.valeviva.financeiro.dto.CadastroExpedicao;
import com.valeviva.financeiro.dto.ListaExpedicao;
import com.valeviva.financeiro.model.Expedicao;
import com.valeviva.financeiro.model.Lote;
import com.valeviva.financeiro.repository.ExpedicaoRepository;
import com.valeviva.financeiro.repository.LoteRepository;
import com.valeviva.financeiro.service.ExpedicaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/expedicoes")
public class ExpedicaoController {

    @Autowired
    private ExpedicaoService expedicaoService;

    @Autowired
    private ExpedicaoRepository expedicaoRepository;

    @Autowired
    private LoteRepository loteRepository;

    // Lista as expedições, da mais recente para a mais antiga
    @GetMapping
    @Transactional(readOnly = true)
    public List<ListaExpedicao> listar() {
        List<Expedicao> expedicoes = expedicaoRepository.findAllByOrderByDataHoraDesc();
        Map<Long, Lote> lotes = loteRepository
                .findAllById(expedicoes.stream().map(Expedicao::getLoteId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Lote::getId, Function.identity()));
        return expedicoes.stream()
                .map(expedicao -> new ListaExpedicao(expedicao, lotes.get(expedicao.getLoteId())))
                .toList();
    }

    @PostMapping
    public ResponseEntity<?> registrarExpedicao(@RequestBody CadastroExpedicao dados) {
        if (dados.produtoId() == null || dados.loteId() == null || dados.usuarioId() == null) {
            return ResponseEntity.badRequest().body("Produto, lote e usuário são obrigatórios.");
        }

        try {
            Expedicao expedicao = expedicaoService.registrarExpedicao(
                    dados.produtoId(),
                    dados.loteId(),
                    dados.quantidade(),
                    dados.destino(),
                    dados.usuarioId()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(expedicao);
        } catch (ResponseStatusException e) {
            String mensagem = e.getReason() != null ? e.getReason() : "Operação não permitida.";
            return ResponseEntity.status(e.getStatusCode()).body(mensagem);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
