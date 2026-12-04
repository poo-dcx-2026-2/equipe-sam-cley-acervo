package br.ufpb.dcx.poo.biblioteca.servico;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.RelatorioService;
import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import br.ufpb.dcx.poo.biblioteca.dominio.Emprestimo;
import br.ufpb.dcx.poo.biblioteca.dominio.Exemplar;
import br.ufpb.dcx.poo.biblioteca.dominio.Item;

/**
 * Relatórios de leitura, com Streams. Só leem o estado: nenhum método altera item, exemplar,
 * usuário ou empréstimo.
 */
class RelatoriosEmMemoria implements RelatorioService {

    private final RegistroDaBiblioteca registro;

    RelatoriosEmMemoria(RegistroDaBiblioteca registro) {
        this.registro = registro;
    }

    /** Empréstimos (ativos e devolvidos) por categoria em minúsculas. Sem empréstimos, mapa vazio. */
    @Override
    public Map<String, Long> emprestimosPorCategoria() {
        return registro.emprestimos().stream()
                .map(this::itemDoEmprestimo)
                .filter(item -> item.getCategoria() != null && !item.getCategoria().isBlank())
                .collect(Collectors.groupingBy(item -> item.getCategoria().toLowerCase(), Collectors.counting()));
    }

    /** Emprestados divididos pelos exemplares em circulação (todos menos os INDISPONIVEL). */
    @Override
    public double taxaDeOcupacaoDoAcervo() {
        List<Exemplar> emCirculacao = registro.exemplares().values().stream()
                .filter(exemplar -> exemplar.getStatus() != StatusExemplar.INDISPONIVEL)
                .toList();
        if (emCirculacao.isEmpty()) {
            return 0.0;
        }
        long emprestados = emCirculacao.stream()
                .filter(exemplar -> exemplar.getStatus() == StatusExemplar.EMPRESTADO)
                .count();
        return (double) emprestados / emCirculacao.size();
    }

    @Override
    public List<ItemView> itensMaisEmprestados(int n) {
        throw new UnsupportedOperationException("Entrega 3: implementar itensMaisEmprestados");
    }

    @Override
    public List<UsuarioView> usuariosComAtraso(LocalDate data) {
        throw new UnsupportedOperationException("Entrega 3: implementar usuariosComAtraso");
    }

    @Override
    public int importarItensEmLote(Path arquivo) throws PersistenciaException {
        throw new UnsupportedOperationException("Fora do escopo da Entrega 3: importação em lote.");
    }

    private Item itemDoEmprestimo(Emprestimo emprestimo) {
        return registro.itens().get(emprestimo.getExemplar().getCodigoDoItem());
    }
}