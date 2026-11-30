package com.valeviva.financeiro.dto;

import java.math.BigDecimal;

// Entrada de estoque em um lote já cadastrado (o produto vem do próprio lote)
public record EntradaLoteDTO(
        BigDecimal quantidade,
        Long usuarioId,
        String origemDestino
) {}
