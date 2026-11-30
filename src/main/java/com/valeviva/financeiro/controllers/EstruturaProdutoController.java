package com.valeviva.financeiro.controllers;

import com.valeviva.financeiro.dto.*;
import com.valeviva.financeiro.model.*;
import com.valeviva.financeiro.repository.ItemBomRepository;
import com.valeviva.financeiro.repository.MaquinaRepository;
import com.valeviva.financeiro.repository.ProdutoRepository;
import com.valeviva.financeiro.repository.RoteiroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// BOM (lista de materiais) e roteiro de fabricação de um produto.
// Os dois são versionados: salvar cria uma nova versão e desativa a anterior,
// assim o histórico fica no banco.
@RestController
@RequestMapping("/produtos/{produtoId}")
public class EstruturaProdutoController {

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ItemBomRepository itemBomRepository;

    @Autowired
    private RoteiroRepository roteiroRepository;

    @Autowired
    private MaquinaRepository maquinaRepository;

    // ---------- BOM ----------

    @GetMapping("/bom")
    public ResponseEntity<?> buscarBom(@PathVariable Long produtoId) {
        if (!produtoRepository.existsById(produtoId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Produto não encontrado.");
        }
        return ResponseEntity.ok(montarBom(produtoId));
    }

    @PutMapping("/bom")
    @Transactional
    public ResponseEntity<?> salvarBom(@PathVariable Long produtoId, @RequestBody CadastroBom dados) {
        Produto produto = produtoRepository.findById(produtoId).orElse(null);
        if (produto == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Produto não encontrado.");
        }

        List<CadastroBom.Item> itens = dados.itens() != null ? dados.itens() : List.of();

        // valida tudo antes de mexer na versão atual
        List<ItemBom> novosItens = new ArrayList<>();
        Set<Long> materiaisUsados = new HashSet<>();
        int novaVersao = itemBomRepository.ultimaVersao(produtoId) + 1;
        LocalDateTime agora = LocalDateTime.now();

        for (CadastroBom.Item item : itens) {
            if (item.materialId() == null) {
                return ResponseEntity.badRequest().body("Escolha o material de todos os itens.");
            }
            if (item.materialId().equals(produtoId)) {
                return ResponseEntity.badRequest().body("Um produto não pode ser material dele mesmo.");
            }
            if (!materiaisUsados.add(item.materialId())) {
                return ResponseEntity.badRequest().body("Cada material só pode aparecer uma vez na BOM.");
            }
            if (item.quantidadePorUnidade() == null || item.quantidadePorUnidade().compareTo(BigDecimal.ZERO) <= 0) {
                return ResponseEntity.badRequest().body("A quantidade por unidade deve ser maior que zero.");
            }
            Produto material = produtoRepository.findById(item.materialId()).orElse(null);
            if (material == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Material " + item.materialId() + " não encontrado.");
            }

            ItemBom novo = new ItemBom();
            novo.setProduto(produto);
            novo.setMaterial(material);
            novo.setQuantidadePorUnidade(item.quantidadePorUnidade());
            novo.setVersao(novaVersao);
            novo.setAtiva(true);
            novo.setCriadoEm(agora);
            novosItens.add(novo);
        }

        for (ItemBom antigo : itemBomRepository.findByProdutoIdAndAtivaTrueOrderByIdAsc(produtoId)) {
            antigo.setAtiva(false);
        }
        itemBomRepository.saveAll(novosItens);

        return ResponseEntity.ok(montarBom(produtoId));
    }

    private BomDTO montarBom(Long produtoId) {
        List<ItemBom> itens = itemBomRepository.findByProdutoIdAndAtivaTrueOrderByIdAsc(produtoId);
        Integer versao = itens.isEmpty() ? null : itens.get(0).getVersao();
        return new BomDTO(produtoId, versao, itens.stream().map(ItemBomDTO::new).toList());
    }

    // ---------- Roteiro ----------

    @GetMapping("/roteiro")
    public ResponseEntity<?> buscarRoteiro(@PathVariable Long produtoId) {
        if (!produtoRepository.existsById(produtoId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Produto não encontrado.");
        }
        return ResponseEntity.ok(montarRoteiro(produtoId));
    }

    @PutMapping("/roteiro")
    @Transactional
    public ResponseEntity<?> salvarRoteiro(@PathVariable Long produtoId, @RequestBody CadastroRoteiro dados) {
        Produto produto = produtoRepository.findById(produtoId).orElse(null);
        if (produto == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Produto não encontrado.");
        }

        List<CadastroRoteiro.Operacao> operacoes = dados.operacoes() != null ? dados.operacoes() : List.of();

        Roteiro novo = new Roteiro();
        novo.setProduto(produto);
        novo.setVersao(roteiroRepository.ultimaVersao(produtoId) + 1);
        novo.setAtivo(true);
        novo.setCriadoEm(LocalDateTime.now());

        int sequencia = 10;
        for (CadastroRoteiro.Operacao dadosOperacao : operacoes) {
            if (dadosOperacao.descricao() == null || dadosOperacao.descricao().isBlank()) {
                return ResponseEntity.badRequest().body("Descreva todas as operações.");
            }
            if (dadosOperacao.tempoPadraoMinutos() == null
                    || dadosOperacao.tempoPadraoMinutos().compareTo(BigDecimal.ZERO) < 0) {
                return ResponseEntity.badRequest().body("O tempo padrão não pode ser negativo.");
            }

            Maquina maquina = null;
            if (dadosOperacao.maquinaId() != null) {
                maquina = maquinaRepository.findById(dadosOperacao.maquinaId()).orElse(null);
                if (maquina == null) {
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                            .body("Máquina " + dadosOperacao.maquinaId() + " não encontrada.");
                }
            }

            Operacao operacao = new Operacao();
            // de 10 em 10, como é comum em roteiros (deixa espaço para inserir operações)
            operacao.setSequencia(sequencia);
            operacao.setDescricao(dadosOperacao.descricao().trim());
            operacao.setMaquina(maquina);
            operacao.setTempoPadraoMinutos(dadosOperacao.tempoPadraoMinutos());
            novo.adicionarOperacao(operacao);
            sequencia += 10;
        }

        for (Roteiro antigo : roteiroRepository.findByProdutoIdAndAtivoTrue(produtoId)) {
            antigo.setAtivo(false);
        }
        roteiroRepository.save(novo);

        return ResponseEntity.ok(montarRoteiro(produtoId));
    }

    private RoteiroDTO montarRoteiro(Long produtoId) {
        return roteiroRepository.findFirstByProdutoIdAndAtivoTrueOrderByVersaoDesc(produtoId)
                .map(roteiro -> new RoteiroDTO(
                        roteiro.getId(),
                        produtoId,
                        roteiro.getVersao(),
                        roteiro.getOperacoes().stream()
                                .sorted(Comparator.comparing(Operacao::getSequencia))
                                .map(OperacaoDTO::new)
                                .toList()))
                .orElse(new RoteiroDTO(null, produtoId, null, List.of()));
    }
}
