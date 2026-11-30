package com.valeviva.financeiro.dto;

import com.valeviva.financeiro.model.Maquina;

// emUso = a máquina aparece em alguma operação de um roteiro ativo
public record MaquinaDTO(Long id, String nome, boolean emUso) {
    public MaquinaDTO(Maquina maquina, boolean emUso) {
        this(maquina.getId(), maquina.getNome(), emUso);
    }
}
