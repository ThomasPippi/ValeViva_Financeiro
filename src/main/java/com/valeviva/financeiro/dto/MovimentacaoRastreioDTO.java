package com.valeviva.financeiro.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovimentacaoRastreioDTO(
        Long id,
        String tipo,
        BigDecimal quantidade,
        LocalDateTime dataHora,
        String usuario,
        String origemDestino,
        Long expedicaoId
) {}
