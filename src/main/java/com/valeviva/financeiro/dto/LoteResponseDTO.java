package com.valeviva.financeiro.dto;

import com.valeviva.financeiro.enums.StatusQualidade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record LoteResponseDTO(
        Long id,
        String codigo,
        Long produtoId,
        String produtoCodigo,
        String produtoNome,
        String unidade,
        String registroAnvisa,
        LocalDate vencimentoAnvisa,
        Long ordemOrigemId,
        LocalDate dataFabricacao,
        LocalDate dataValidade,
        boolean vencido,
        boolean anvisaVencida,
        StatusQualidade statusQualidade,
        String observacaoQualidade,
        BigDecimal saldoAtual,
        LocalDateTime criadoEm
) {}
