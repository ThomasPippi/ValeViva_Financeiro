package com.valeviva.financeiro.dto;

import java.math.BigDecimal;
import java.util.List;

// Substitui a BOM inteira do produto: os itens enviados viram uma nova versão
public record CadastroBom(List<Item> itens) {
    public record Item(Long materialId, BigDecimal quantidadePorUnidade) {}
}
