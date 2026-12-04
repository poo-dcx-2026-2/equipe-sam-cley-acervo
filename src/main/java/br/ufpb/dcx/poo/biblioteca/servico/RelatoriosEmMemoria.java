package br.ufpb.dcx.poo.biblioteca.servico;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.RelatorioService;
import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import br.ufpb.dcx.poo.biblioteca.dominio.Emprestimo;
import br.ufpb.dcx.poo.biblioteca.dominio.Exemplar;
import br.ufpb.dcx.poo.biblioteca.dominio.Item;
import br.ufpb.dcx.poo.biblioteca.dominio.Usuario;
import br.ufpb.dcx.poo.biblioteca.dominio.Validacao;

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

    /**
     * Os n itens com mais empréstimos, do maior para o menor. Empate: título em ordem alfabética,
     * ignorando maiúsculas. Itens sem empréstimo não aparecem.
     *
     * @throws DadosInvalidosException se n for menor ou igual a zero
     */
    @Override
    public List<ItemView> itensMaisEmprestados(int n) {
        if (n <= 0) {
            throw new DadosInvalidosException("n deve ser maior que zero: " + n);
        }
        Map<String, Long> emprestimosPorItem = registro.emprestimos().stream()
                .collect(Collectors.groupingBy(e -> e.getExemplar().getCodigoDoItem(), Collectors.counting()));
        return emprestimosPorItem.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(e -> registro.itens().get(e.getKey()).getTitulo().toLowerCase())
                        .thenComparing(e -> e.getKey()))
                .limit(n)
                .map(e -> registro.itens().get(e.getKey()).paraView())
                .toList();
    }

    /**
     * Usuários com pelo menos um empréstimo não devolvido e vencido antes da data. Cada usuário
     * aparece uma vez, em ordem de matrícula.
     *
     * @throws DadosInvalidosException se a data for nula
     */
    @Override
    public List<UsuarioView> usuariosComAtraso(LocalDate data) {
        Validacao.exigirPresente(data, "data");
        return registro.emprestimos().stream()
                .filter(e -> e.estaAtrasadoEm(data))
                .map(Emprestimo::getUsuario)
                .distinct()
                .sorted(Comparator.comparing(Usuario::getMatricula))
                .map(Usuario::paraView)
                .toList();
    }

    @Override
    public int importarItensEmLote(Path arquivo) throws PersistenciaException {
        throw new UnsupportedOperationException("Fora do escopo da Entrega 3: importação em lote.");
    }

    private Item itemDoEmprestimo(Emprestimo emprestimo) {
        return registro.itens().get(emprestimo.getExemplar().getCodigoDoItem());
    }
}