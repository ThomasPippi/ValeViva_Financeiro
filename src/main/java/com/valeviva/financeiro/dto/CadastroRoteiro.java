package com.valeviva.financeiro.dto;

import java.math.BigDecimal;
import java.util.List;

// Substitui o roteiro do produto; a sequência segue a ordem da lista
public record CadastroRoteiro(List<Operacao> operacoes) {
    public record Operacao(String descricao, Long maquinaId, BigDecimal tempoPadraoMinutos) {}
}
