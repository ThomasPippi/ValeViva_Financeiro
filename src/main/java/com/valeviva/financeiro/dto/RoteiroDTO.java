package com.valeviva.financeiro.dto;

import java.util.List;

// id e versao = null quando o produto ainda não tem roteiro
public record RoteiroDTO(Long id, Long produtoId, Integer versao, List<OperacaoDTO> operacoes) {}
