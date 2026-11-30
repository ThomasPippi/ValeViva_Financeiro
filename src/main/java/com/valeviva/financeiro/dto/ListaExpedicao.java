package com.valeviva.financeiro.dto;

import com.valeviva.financeiro.model.Expedicao;
import com.valeviva.financeiro.model.Lote;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Linha da listagem de expedições (o produto vem do lote expedido)
public record ListaExpedicao(
        Long id,
        Long loteId,
        String codigoLote,
        String codigoProduto,
        String nomeProduto,
        BigDecimal quantidade,
        String destino,
        LocalDateTime dataHora
) {
    public ListaExpedicao(Expedicao expedicao, Lote lote) {
        this(
                expedicao.getId(),
                expedicao.getLoteId(),
                lote != null ? lote.getCodigo() : String.valueOf(expedicao.getLoteId()),
                lote != null ? lote.getProduto().getCodigo() : null,
                lote != null ? lote.getProduto().getNome() : null,
                expedicao.getQuantidade(),
                expedicao.getDestino(),
                expedicao.getDataHora()
        );
    }
}
