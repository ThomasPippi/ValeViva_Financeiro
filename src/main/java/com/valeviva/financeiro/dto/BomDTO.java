package com.valeviva.financeiro.dto;

import java.util.List;

// versao = null quando o produto ainda não tem BOM
public record BomDTO(Long produtoId, Integer versao, List<ItemBomDTO> itens) {}
