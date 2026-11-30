package com.valeviva.financeiro.dto;

import com.valeviva.financeiro.model.ItemBom;

import java.math.BigDecimal;

public record ItemBomDTO(
        Long id,
        Long materialId,
        String codigoMaterial,
        String nomeMaterial,
        String unidade,
        BigDecimal quantidadePorUnidade,
        int estoqueAtual
) {
    public ItemBomDTO(ItemBom item) {
        this(
                item.getId(),
                item.getMaterial().getId(),
                item.getMaterial().getCodigo(),
                item.getMaterial().getNome(),
                item.getMaterial().getUnidade(),
                item.getQuantidadePorUnidade(),
                item.getMaterial().getQuantidade_estoque()
        );
    }
}
