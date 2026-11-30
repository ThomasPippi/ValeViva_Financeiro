package com.valeviva.financeiro.repository;

import com.valeviva.financeiro.model.ItemBom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ItemBomRepository extends JpaRepository<ItemBom, Long> {

    // itens da versão em uso da BOM do produto
    List<ItemBom> findByProdutoIdAndAtivaTrueOrderByIdAsc(Long produtoId);

    @Query("select coalesce(max(i.versao), 0) from ItemBom i where i.produto.id = :produtoId")
    int ultimaVersao(@Param("produtoId") Long produtoId);
}
