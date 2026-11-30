package com.valeviva.financeiro.repository;

import com.valeviva.financeiro.model.Maquina;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface MaquinaRepository extends JpaRepository<Maquina, Long> {

    List<Maquina> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCase(String nome);

    // ids das máquinas usadas em operações de roteiros ativos
    @Query("select distinct o.maquina.id from Operacao o where o.maquina is not null and o.roteiro.ativo = true")
    Set<Long> idsEmUsoEmRoteiroAtivo();
}
