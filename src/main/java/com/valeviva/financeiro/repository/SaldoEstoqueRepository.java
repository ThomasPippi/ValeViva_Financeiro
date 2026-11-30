package com.valeviva.financeiro.repository;

// Importa a classe que representa o saldo do estoque
import com.valeviva.financeiro.model.SaldoEstoque;

// Permite trabalhar com identificadores do tipo Long
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

// Interface responsável pelas operações no banco de dados
public interface SaldoEstoqueRepository extends JpaRepository<SaldoEstoque, Long> {

    // Busca o saldo de estoque de um produto em um lote específico
    java.util.Optional<SaldoEstoque> findByProdutoIdAndLoteId(
            Long produtoId,
            Long loteId
    );

    // Saldos de um lote (normalmente um só, pois o lote pertence a um produto)
    List<SaldoEstoque> findByLoteId(Long loteId);

    // Saldos de vários lotes de uma vez (listagem de lotes)
    List<SaldoEstoque> findByLoteIdIn(Collection<Long> loteIds);
}
