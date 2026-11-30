package com.valeviva.financeiro.controllers;

import com.valeviva.financeiro.dto.*;
import com.valeviva.financeiro.enums.StatusQualidade;
import com.valeviva.financeiro.service.LoteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/lotes")
public class LoteController {

    private final LoteService loteService;

    public LoteController(LoteService loteService) {
        this.loteService = loteService;
    }

    // GET /lotes?produtoId=&ordemId=&status=
    @GetMapping
    public List<LoteResponseDTO> listar(
            @RequestParam(required = false) Long produtoId,
            @RequestParam(required = false) Long ordemId,
            @RequestParam(required = false) StatusQualidade status) {
        return loteService.listar(produtoId, ordemId, status);
    }

    @GetMapping("/{codigo}")
    public LoteResponseDTO buscar(@PathVariable String codigo) {
        return loteService.buscar(codigo);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoteResponseDTO criar(@RequestBody LoteRequestDTO dto) {
        return loteService.criar(dto);
    }

    @PutMapping("/{codigo}")
    public LoteResponseDTO atualizar(@PathVariable String codigo, @RequestBody LoteRequestDTO dto) {
        return loteService.atualizar(codigo, dto);
    }

    @DeleteMapping("/{codigo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable String codigo) {
        loteService.excluir(codigo);
    }

    @PatchMapping("/{codigo}/qualidade")
    public LoteResponseDTO atualizarQualidade(@PathVariable String codigo,
                                              @RequestBody QualidadeUpdateDTO dto) {
        return loteService.atualizarQualidade(codigo, dto);
    }

    @PostMapping("/{codigo}/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    public LoteResponseDTO registrarEntrada(@PathVariable String codigo, @RequestBody EntradaLoteDTO dto) {
        return loteService.registrarEntrada(codigo, dto);
    }

    @GetMapping("/{codigo}/rastreabilidade")
    public RastreabilidadeResponseDTO rastreabilidade(@PathVariable String codigo) {
        return loteService.rastreabilidade(codigo);
    }

    // Erros voltam como texto puro, que o frontend mostra direto ao usuário
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> tratarErro(ResponseStatusException e) {
        String mensagem = e.getReason() != null ? e.getReason() : "Operação não permitida.";
        return ResponseEntity.status(e.getStatusCode()).body(mensagem);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> tratarErro(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
