package com.valeviva.financeiro.service;

import com.valeviva.financeiro.dto.EntradaLoteDTO;
import com.valeviva.financeiro.dto.LoteRequestDTO;
import com.valeviva.financeiro.dto.LoteResponseDTO;
import com.valeviva.financeiro.dto.MovimentacaoRastreioDTO;
import com.valeviva.financeiro.dto.QualidadeUpdateDTO;
import com.valeviva.financeiro.dto.RastreabilidadeResponseDTO;
import com.valeviva.financeiro.enums.StatusQualidade;
import com.valeviva.financeiro.model.Expedicao;
import com.valeviva.financeiro.model.Lote;
import com.valeviva.financeiro.model.OrdemProducao;
import com.valeviva.financeiro.model.Produto;
import com.valeviva.financeiro.model.SaldoEstoque;
import com.valeviva.financeiro.repository.ExpedicaoRepository;
import com.valeviva.financeiro.repository.LoteRepository;
import com.valeviva.financeiro.repository.MovimentacaoEstoqueRepository;
import com.valeviva.financeiro.repository.OrdemProducaoRepository;
import com.valeviva.financeiro.repository.ProdutoRepository;
import com.valeviva.financeiro.repository.SaldoEstoqueRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class LoteService {

    // sem login no sistema ainda: usuário padrão das movimentações
    private static final long USUARIO_PADRAO = 1L;

    private final LoteRepository loteRepository;
    private final ProdutoRepository produtoRepository;
    private final OrdemProducaoRepository ordemProducaoRepository;
    private final SaldoEstoqueRepository saldoEstoqueRepository;
    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    private final ExpedicaoRepository expedicaoRepository;
    private final EstoqueService estoqueService;

    public LoteService(
            LoteRepository loteRepository,
            ProdutoRepository produtoRepository,
            OrdemProducaoRepository ordemProducaoRepository,
            SaldoEstoqueRepository saldoEstoqueRepository,
            MovimentacaoEstoqueRepository movimentacaoEstoqueRepository,
            ExpedicaoRepository expedicaoRepository,
            EstoqueService estoqueService
    ) {
        this.loteRepository = loteRepository;
        this.produtoRepository = produtoRepository;
        this.ordemProducaoRepository = ordemProducaoRepository;
        this.saldoEstoqueRepository = saldoEstoqueRepository;
        this.movimentacaoEstoqueRepository = movimentacaoEstoqueRepository;
        this.expedicaoRepository = expedicaoRepository;
        this.estoqueService = estoqueService;
    }

    // ---------- Consultas ----------

    /** Lista os lotes (mais recentes primeiro), com filtros opcionais. */
    @Transactional(readOnly = true)
    public List<LoteResponseDTO> listar(Long produtoId, Long ordemId, StatusQualidade status) {
        List<Lote> lotes = loteRepository.findAllByOrderByCriadoEmDesc().stream()
                .filter(l -> produtoId == null || produtoId.equals(l.getProduto().getId()))
                .filter(l -> ordemId == null || (l.getOrdemOrigem() != null && ordemId.equals(l.getOrdemOrigem().getId())))
                .filter(l -> status == null || status == l.getStatusQualidade())
                .toList();

        // soma os saldos de todos os lotes numa consulta só
        Map<Long, BigDecimal> saldos = saldoEstoqueRepository
                .findByLoteIdIn(lotes.stream().map(Lote::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(
                        SaldoEstoque::getLoteId,
                        Collectors.reducing(BigDecimal.ZERO, this::quantidadeDe, BigDecimal::add)
                ));

        return lotes.stream()
                .map(l -> toResponse(l, saldos.getOrDefault(l.getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Transactional(readOnly = true)
    public LoteResponseDTO buscar(String codigo) {
        Lote lote = buscarPorCodigo(codigo);
        return toResponse(lote, saldoDoLote(lote));
    }

    // ---------- Cadastro ----------

    @Transactional
    public LoteResponseDTO criar(LoteRequestDTO dto) {
        validarDados(dto);

        String codigoLimpo = dto.codigo().trim();
        if (loteRepository.existsByCodigoIgnoreCase(codigoLimpo)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um lote com o código informado.");
        }

        Produto produto = buscarProduto(dto.produtoId());

        Lote lote = new Lote();
        lote.setCodigo(codigoLimpo);
        lote.setProduto(produto);
        lote.setOrdemOrigem(buscarOrdemDoProduto(dto.ordemOrigemId(), produto));
        lote.setDataFabricacao(dto.dataFabricacao());
        lote.setDataValidade(dto.dataValidade());
        lote.setStatusQualidade(StatusQualidade.QUARENTENA);

        Lote salvo = loteRepository.save(lote);
        return toResponse(salvo, BigDecimal.ZERO);
    }

    @Transactional
    public LoteResponseDTO atualizar(String codigo, LoteRequestDTO dto) {
        validarDados(dto);
        Lote lote = buscarPorCodigo(codigo);

        String novoCodigo = dto.codigo().trim();
        if (!novoCodigo.equalsIgnoreCase(lote.getCodigo())
                && loteRepository.existsByCodigoIgnoreCase(novoCodigo)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um lote com o código informado.");
        }

        // o saldo e o histórico ficam presos ao produto: depois de movimentado, não troca mais
        Produto produto = lote.getProduto();
        if (!produto.getId().equals(dto.produtoId())) {
            if (movimentacaoEstoqueRepository.existsByLoteId(lote.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "O produto não pode ser alterado: o lote já tem movimentações de estoque.");
            }
            produto = buscarProduto(dto.produtoId());
        }

        lote.setCodigo(novoCodigo);
        lote.setProduto(produto);
        lote.setOrdemOrigem(buscarOrdemDoProduto(dto.ordemOrigemId(), produto));
        lote.setDataFabricacao(dto.dataFabricacao());
        lote.setDataValidade(dto.dataValidade());

        Lote salvo = loteRepository.save(lote);
        return toResponse(salvo, saldoDoLote(salvo));
    }

    /** Só exclui lote sem histórico: depois de movimentado ele faz parte da rastreabilidade. */
    @Transactional
    public void excluir(String codigo) {
        Lote lote = buscarPorCodigo(codigo);

        if (movimentacaoEstoqueRepository.existsByLoteId(lote.getId())
                || expedicaoRepository.existsByLoteId(lote.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O lote já tem movimentações de estoque ou expedições e não pode ser excluído (rastreabilidade).");
        }

        // saldos zerados que possam ter ficado (ex.: ajuste manual)
        saldoEstoqueRepository.deleteAll(saldoEstoqueRepository.findByLoteId(lote.getId()));
        loteRepository.delete(lote);
    }

    // ---------- Qualidade (RN06) ----------

    @Transactional
    public LoteResponseDTO atualizarQualidade(String codigo, QualidadeUpdateDTO dto) {
        if (dto == null || dto.statusQualidade() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status de qualidade é obrigatório.");
        }

        Lote lote = buscarPorCodigo(codigo);
        if (dto.statusQualidade() == StatusQualidade.APROVADO && lote.isVencido()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Lote vencido não pode ser aprovado.");
        }

        String observacao = dto.observacao() != null ? dto.observacao().trim() : null;
        lote.setStatusQualidade(dto.statusQualidade());
        lote.setObservacaoQualidade(observacao == null || observacao.isEmpty() ? null : observacao);

        Lote salvo = loteRepository.save(lote);
        return toResponse(salvo, saldoDoLote(salvo));
    }

    // ---------- Estoque ----------

    /** Entrada de estoque no lote (produção concluída, recebimento de compra, ajuste). */
    @Transactional
    public LoteResponseDTO registrarEntrada(String codigo, EntradaLoteDTO dto) {
        if (dto == null || dto.quantidade() == null || dto.quantidade().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade deve ser maior que zero.");
        }

        Lote lote = buscarPorCodigo(codigo);
        if (lote.getStatusQualidade() == StatusQualidade.REPROVADO) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Lote reprovado na qualidade não pode receber entradas.");
        }

        String origem = dto.origemDestino() != null && !dto.origemDestino().isBlank()
                ? dto.origemDestino().trim()
                : lote.getOrdemOrigem() != null ? "OP-" + lote.getOrdemOrigem().getId() : "Entrada manual";

        estoqueService.registrarEntrada(
                lote.getProduto().getId(),
                lote.getId(),
                dto.quantidade(),
                dto.usuarioId() != null ? dto.usuarioId() : USUARIO_PADRAO,
                origem
        );

        return toResponse(lote, saldoDoLote(lote));
    }

    // ---------- Expedição ----------

    @Transactional(readOnly = true)
    public void validarLoteParaExpedicao(Long loteId) {
        if (loteId == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Lote é obrigatório para expedição.");
        }

        Lote lote = loteRepository.findById(loteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lote não encontrado."));

        if (lote.isVencido()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Lote vencido não pode ser expedido.");
        }

        if (lote.getStatusQualidade() != StatusQualidade.APROVADO) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Lote precisa estar APROVADO na qualidade para expedição.");
        }

        if (isAnvisaVencida(lote.getProduto())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Produto do lote está com registro ANVISA vencido.");
        }
    }

    // ---------- Rastreabilidade (RN07) ----------

    @Transactional(readOnly = true)
    public RastreabilidadeResponseDTO rastreabilidade(String codigo) {
        Lote lote = buscarPorCodigo(codigo);
        BigDecimal saldoAtual = saldoDoLote(lote);

        List<MovimentacaoRastreioDTO> historico = movimentacaoEstoqueRepository
                .findByLoteIdOrderByDataHoraAsc(lote.getId())
                .stream()
                .map(m -> new MovimentacaoRastreioDTO(
                        m.getId(),
                        m.getTipo() != null ? m.getTipo().name() : "",
                        m.getQuantidade() != null ? m.getQuantidade() : BigDecimal.ZERO,
                        m.getDataHora(),
                        m.getUsuarioId() != null ? "Usuário #" + m.getUsuarioId() : "—",
                        m.getOrigemDestino(),
                        m.getExpedicaoId()
                ))
                .toList();

        List<String> destinos = expedicaoRepository.findByLoteId(lote.getId()).stream()
                .map(Expedicao::getDestino)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        return new RastreabilidadeResponseDTO(toResponse(lote, saldoAtual), saldoAtual, historico, destinos);
    }

    // ---------- Auxiliares ----------

    private void validarDados(LoteRequestDTO dto) {
        if (dto == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados do lote são obrigatórios.");
        }
        if (dto.codigo() == null || dto.codigo().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código do lote é obrigatório.");
        }
        if (dto.codigo().trim().length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código do lote deve ter no máximo 100 caracteres.");
        }
        if (dto.produtoId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto do lote é obrigatório.");
        }
        if (dto.dataFabricacao() == null || dto.dataValidade() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datas de fabricação e validade são obrigatórias.");
        }
        if (dto.dataValidade().isBefore(dto.dataFabricacao())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Data de validade não pode ser anterior à data de fabricação.");
        }
    }

    private Produto buscarProduto(Long produtoId) {
        return produtoRepository.findById(produtoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado."));
    }

    /** A OP de origem é opcional, mas quando informada tem que produzir o mesmo produto do lote. */
    private OrdemProducao buscarOrdemDoProduto(Long ordemId, Produto produto) {
        if (ordemId == null) {
            return null;
        }
        OrdemProducao ordem = ordemProducaoRepository.findById(ordemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ordem de produção não encontrada."));
        if (ordem.getProduto() == null || !ordem.getProduto().getId().equals(produto.getId())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "A ordem de produção OP-" + ordemId + " não produz o produto do lote.");
        }
        return ordem;
    }

    private Lote buscarPorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código do lote é obrigatório.");
        }
        return loteRepository.findByCodigoIgnoreCase(codigo.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lote não encontrado: " + codigo));
    }

    private BigDecimal saldoDoLote(Lote lote) {
        return saldoEstoqueRepository.findByLoteId(lote.getId()).stream()
                .map(this::quantidadeDe)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal quantidadeDe(SaldoEstoque saldo) {
        return saldo.getQuantidade() != null ? saldo.getQuantidade() : BigDecimal.ZERO;
    }

    private boolean isAnvisaVencida(Produto produto) {
        if (produto == null || produto.getVencimento_anvisa() == null) {
            return false;
        }
        return produto.getVencimento_anvisa().isBefore(LocalDate.now());
    }

    private LoteResponseDTO toResponse(Lote lote, BigDecimal saldoAtual) {
        Produto produto = lote.getProduto();

        return new LoteResponseDTO(
                lote.getId(),
                lote.getCodigo(),
                produto != null ? produto.getId() : null,
                produto != null ? produto.getCodigo() : null,
                produto != null ? produto.getNome() : null,
                produto != null ? produto.getUnidade() : null,
                produto != null ? produto.getRegistro_anvisa() : null,
                produto != null ? produto.getVencimento_anvisa() : null,
                lote.getOrdemOrigem() != null ? lote.getOrdemOrigem().getId() : null,
                lote.getDataFabricacao(),
                lote.getDataValidade(),
                lote.isVencido(),
                isAnvisaVencida(produto),
                lote.getStatusQualidade(),
                lote.getObservacaoQualidade(),
                saldoAtual,
                lote.getCriadoEm()
        );
    }
}
