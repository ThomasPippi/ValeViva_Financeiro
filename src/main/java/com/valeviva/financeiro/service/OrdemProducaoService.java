package com.valeviva.financeiro.service;

import com.valeviva.financeiro.enums.StatusOrdem;
import com.valeviva.financeiro.model.ItemBom;
import com.valeviva.financeiro.model.OrdemProducao;
import com.valeviva.financeiro.model.Produto;
import com.valeviva.financeiro.repository.ItemBomRepository;
import com.valeviva.financeiro.repository.OrdemProducaoRepository;
import com.valeviva.financeiro.repository.ProdutoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

// Verificação e confirmação de materiais da OP.
// A necessidade vem da BOM ativa do produto (item_bom) e o disponível do
// estoque do material (produto.quantidade_estoque) — o mesmo estoque que os
// pedidos de compra alimentam no recebimento.
@Service
public class OrdemProducaoService {

    private static final String EMITIDA = "EMITIDA";

    private final OrdemProducaoRepository ordemProducaoRepository;
    private final ItemBomRepository itemBomRepository;
    private final ProdutoRepository produtoRepository;

    public OrdemProducaoService(OrdemProducaoRepository ordemProducaoRepository,
                                ItemBomRepository itemBomRepository,
                                ProdutoRepository produtoRepository) {
        this.ordemProducaoRepository = ordemProducaoRepository;
        this.itemBomRepository = itemBomRepository;
        this.produtoRepository = produtoRepository;
    }

    public record ItemNecessidadeDTO(
            Long materialId,
            String codigoMaterial,
            String descricaoMaterial,
            String unidade,
            double necessario,
            double disponivel,
            double falta
    ) {}

    public record OrdemProducaoDetalheDTO(
            Long id,
            String numero,
            Long produtoId,
            String codigoProduto,
            String descricaoProduto,
            Integer quantidade,
            String prazo,
            Integer prioridade,
            String status,
            String emitidaEm,
            // false quando o produto não tem BOM: não dá para verificar materiais
            boolean temBom,
            // todos os materiais da BOM
            List<ItemNecessidadeDTO> necessidades,
            // só os que faltam (mantido para as telas que já usam esse campo)
            List<ItemNecessidadeDTO> faltas
    ) {}

    /** Detalhe da OP com a verificação de materiais, sem alterar nada. */
    @Transactional(readOnly = true)
    public OrdemProducaoDetalheDTO detalhar(Long id) {
        OrdemProducao op = buscar(id);
        return toDetalheDTO(op, calcularNecessidades(op));
    }

    /**
     * Confirma os materiais: se algum falta, a OP fica AGUARDANDO_MATERIAIS;
     * se tem tudo, baixa o estoque dos materiais e a OP fica LIBERADA.
     */
    @Transactional
    public OrdemProducaoDetalheDTO confirmarMateriais(Long id) {
        OrdemProducao op = buscar(id);

        String statusAtual = op.getStatus() != null ? op.getStatus() : EMITIDA;
        if (!EMITIDA.equals(statusAtual) && !StatusOrdem.AGUARDANDO_MATERIAIS.name().equals(statusAtual)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é possível confirmar materiais de uma ordem com status " + statusAtual + ".");
        }

        List<ItemBom> bom = itemBomRepository.findByProdutoIdAndAtivaTrueOrderByIdAsc(op.getProduto().getId());
        if (bom.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O produto " + op.getProduto().getCodigo() + " não tem BOM cadastrada. "
                            + "Cadastre a lista de materiais antes de confirmar.");
        }

        List<ItemNecessidadeDTO> necessidades = calcularNecessidades(op);
        boolean faltaAlgo = necessidades.stream().anyMatch(n -> n.falta() > 0);

        if (faltaAlgo) {
            op.setStatus(StatusOrdem.AGUARDANDO_MATERIAIS.name());
            return toDetalheDTO(ordemProducaoRepository.save(op), necessidades);
        }

        BigDecimal quantidadeOp = BigDecimal.valueOf(op.getQuantidade() != null ? op.getQuantidade() : 0);
        for (ItemBom item : bom) {
            Produto material = item.getMaterial();
            // o estoque do produto é inteiro: consome arredondando para cima
            int consumo = item.calcularNecessidade(quantidadeOp).setScale(0, RoundingMode.CEILING).intValue();
            material.setQuantidade_estoque(Math.max(0, material.getQuantidade_estoque() - consumo));
            produtoRepository.save(material);
        }

        op.setStatus(StatusOrdem.LIBERADA.name());
        OrdemProducao salva = ordemProducaoRepository.save(op);
        return toDetalheDTO(salva, calcularNecessidades(salva));
    }

    private OrdemProducao buscar(Long id) {
        return ordemProducaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Ordem de produção não encontrada."));
    }

    private List<ItemNecessidadeDTO> calcularNecessidades(OrdemProducao op) {
        BigDecimal quantidadeOp = BigDecimal.valueOf(op.getQuantidade() != null ? op.getQuantidade() : 0);

        return itemBomRepository.findByProdutoIdAndAtivaTrueOrderByIdAsc(op.getProduto().getId()).stream()
                .map(item -> {
                    Produto material = item.getMaterial();
                    BigDecimal necessario = item.calcularNecessidade(quantidadeOp);
                    BigDecimal disponivel = BigDecimal.valueOf(material.getQuantidade_estoque());
                    BigDecimal falta = necessario.subtract(disponivel).max(BigDecimal.ZERO);
                    return new ItemNecessidadeDTO(
                            material.getId(),
                            material.getCodigo(),
                            material.getNome(),
                            material.getUnidade(),
                            necessario.doubleValue(),
                            disponivel.doubleValue(),
                            falta.doubleValue());
                })
                .toList();
    }

    private OrdemProducaoDetalheDTO toDetalheDTO(OrdemProducao op, List<ItemNecessidadeDTO> necessidades) {
        Produto p = op.getProduto();
        return new OrdemProducaoDetalheDTO(
                op.getId(),
                "OP-" + op.getId(),
                p != null ? p.getId() : null,
                p != null ? p.getCodigo() : null,
                p != null ? p.getNome() : null,
                op.getQuantidade(),
                op.getPrazo() != null ? op.getPrazo().toString() : "",
                op.getPrioridade() != null ? op.getPrioridade() : 1,
                op.getStatus() != null ? op.getStatus() : EMITIDA,
                op.getDataCriacao() != null ? op.getDataCriacao().toString() : null,
                !necessidades.isEmpty(),
                necessidades,
                necessidades.stream().filter(n -> n.falta() > 0).toList()
        );
    }
}
