package com.valeviva.financeiro.dto;

import com.valeviva.financeiro.model.Operacao;

import java.math.BigDecimal;

public record OperacaoDTO(
        Long id,
        Integer sequencia,
        String descricao,
        Long maquinaId,
        String maquinaNome,
        BigDecimal tempoPadraoMinutos
) {
    public OperacaoDTO(Operacao operacao) {
        this(
                operacao.getId(),
                operacao.getSequencia(),
                operacao.getDescricao(),
                operacao.getMaquina() != null ? operacao.getMaquina().getId() : null,
                operacao.getMaquina() != null ? operacao.getMaquina().getNome() : null,
                operacao.getTempoPadraoMinutos()
        );
    }
}
