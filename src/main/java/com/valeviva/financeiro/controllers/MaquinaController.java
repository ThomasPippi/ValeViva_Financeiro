package com.valeviva.financeiro.controllers;

import com.valeviva.financeiro.dto.MaquinaDTO;
import com.valeviva.financeiro.model.Maquina;
import com.valeviva.financeiro.repository.MaquinaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

// Máquinas usadas nas operações do roteiro
@RestController
@RequestMapping("/maquinas")
public class MaquinaController {

    @Autowired
    private MaquinaRepository maquinaRepository;

    @GetMapping
    public List<MaquinaDTO> listar() {
        Set<Long> emUso = maquinaRepository.idsEmUsoEmRoteiroAtivo();
        return maquinaRepository.findAllByOrderByNomeAsc().stream()
                .map(maquina -> new MaquinaDTO(maquina, emUso.contains(maquina.getId())))
                .toList();
    }

    public record CadastroMaquina(String nome) {}

    @PostMapping
    public ResponseEntity<?> cadastrar(@RequestBody CadastroMaquina dados) {
        if (dados.nome() == null || dados.nome().isBlank()) {
            return ResponseEntity.badRequest().body("Informe o nome da máquina.");
        }
        if (maquinaRepository.existsByNomeIgnoreCase(dados.nome().trim())) {
            return ResponseEntity.badRequest().body("Já existe uma máquina com esse nome.");
        }
        Maquina maquina = new Maquina();
        maquina.setNome(dados.nome().trim());
        return ResponseEntity.status(HttpStatus.CREATED).body(new MaquinaDTO(maquinaRepository.save(maquina), false));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> excluir(@PathVariable Long id) {
        if (!maquinaRepository.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Máquina não encontrada.");
        }
        try {
            maquinaRepository.deleteById(id);
            maquinaRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // operacao.maquina_id não tem cascata: máquina usada em roteiro não pode sair
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("A máquina está sendo usada em um roteiro e não pode ser excluída.");
        }
        return ResponseEntity.noContent().build();
    }
}
