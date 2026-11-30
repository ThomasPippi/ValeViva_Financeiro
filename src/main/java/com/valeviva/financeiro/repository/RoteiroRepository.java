package com.valeviva.financeiro.repository;

import com.valeviva.financeiro.model.Roteiro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoteiroRepository extends JpaRepository<Roteiro, Long> {

    // roteiro em uso do produto
    Optional<Roteiro> findFirstByProdutoIdAndAtivoTrueOrderByVersaoDesc(Long produtoId);

    List<Roteiro> findByProdutoIdAndAtivoTrue(Long produtoId);

    @Query("select coalesce(max(r.versao), 0) from Roteiro r where r.produto.id = :produtoId")
    int ultimaVersao(@Param("produtoId") Long produtoId);
}
