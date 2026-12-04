package br.ufpb.dcx.poo.biblioteca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.ufpb.dcx.poo.biblioteca.contrato.Biblioteca;
import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;

/**
 * Relatórios itensMaisEmprestados e usuariosComAtraso, pela Fábrica.
 * Datas fixas: empréstimos na segunda, 2 de novembro de 2026; o prazo vence em 16.
 */
class RelatorioTopItensEAtrasoTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 2);
    private static final LocalDate DIA_PREVISTO = LocalDate.of(2026, 11, 16);
    private static final LocalDate DIA_SEGUINTE = LocalDate.of(2026, 11, 17);

    private Biblioteca biblioteca;

    /**
     * Contagens de empréstimos (ativos e devolvidos): Refatoração 2, Carcassonne 1,
     * Código Limpo 1, Effective Java 1, Sem Empréstimo 0.
     */
    @BeforeEach
    void criarAcervoComEmprestimos() throws BibliotecaException {
        biblioteca = Fabrica.novaBiblioteca();
        biblioteca.acervo().cadastrarItem("L1", "Refatoração", "Fowler", "livro", 2004);
        biblioteca.acervo().cadastrarItem("A1", "Código Limpo", "Martin", "livro", 2009);
        biblioteca.acervo().cadastrarItem("M5", "Effective Java", "Bloch", "livro", 2018);
        biblioteca.acervo().cadastrarItem("L4", "Sem Empréstimo", "Ninguém", "livro", 2000);
        biblioteca.acervo().cadastrarItem("Z9", "Carcassonne", "Wrede", "jogo", 2000);
        biblioteca.acervo().adicionarExemplar("L1", "T-1");
        biblioteca.acervo().adicionarExemplar("L1", "T-2");
        biblioteca.acervo().adicionarExemplar("A1", "T-3");
        biblioteca.acervo().adicionarExemplar("M5", "T-4");
        biblioteca.acervo().adicionarExemplar("L4", "T-5");
        biblioteca.acervo().adicionarExemplar("Z9", "J-1");
        biblioteca.usuarios().cadastrarUsuario("2026001", "Ana");
        biblioteca.usuarios().cadastrarUsuario("2026002", "Bruno");

        biblioteca.emprestimos().emprestar("T-1", "2026001", SEGUNDA);
        biblioteca.emprestimos().emprestar("T-2", "2026001", SEGUNDA);
        biblioteca.emprestimos().devolver("T-2", SEGUNDA.plusDays(3)); // devolvido continua contando
        biblioteca.emprestimos().emprestar("T-3", "2026002", SEGUNDA);
        biblioteca.emprestimos().emprestar("T-4", "2026001", SEGUNDA);
        biblioteca.emprestimos().emprestar("J-1", "2026002", SEGUNDA);
    }

    @ParameterizedTest(name = "top {0} termina em {1}")
    @CsvSource({"1,Refatoração", "2,Carcassonne", "4,Effective Java"})
    @DisplayName("empates são desfeitos pelo título, ignorando maiúsculas")
    void empateDesfeitoPeloTitulo(int n, String ultimoTitulo) {
        List<ItemView> top = biblioteca.relatorios().itensMaisEmprestados(n);

        assertEquals(n, top.size());
        assertEquals(ultimoTitulo, top.get(n - 1).titulo());
    }

    @ParameterizedTest(name = "n = {0} é inválido")
    @ValueSource(ints = {0, -1, -10})
    @DisplayName("n menor ou igual a zero é DadosInvalidos")
    void nInvalido(int n) {
        assertThrows(DadosInvalidosException.class, () -> biblioteca.relatorios().itensMaisEmprestados(n));
    }

    @Test
    @DisplayName("ranking completo sai na ordem certa mesmo quando os códigos não seguem a ordem dos títulos")
    void rankingCompletoEmOrdem() {
        List<String> titulos = biblioteca.relatorios().itensMaisEmprestados(4).stream()
                .map(ItemView::titulo).toList();

        assertEquals(List.of("Refatoração", "Carcassonne", "Código Limpo", "Effective Java"), titulos);
    }

    @Test
    @DisplayName("casos-limite: item sem empréstimo não aparece, mesmo com n maior que a quantidade")
    void itemSemEmprestimoNaoAparece() {
        List<ItemView> top = biblioteca.relatorios().itensMaisEmprestados(10);

        assertEquals(4, top.size());
        assertFalse(top.stream().anyMatch(item -> item.titulo().equals("Sem Empréstimo")));
    }

    @Test
    @DisplayName("casos-limite: emprestimos devolvidos contam no ranking, como os ativos")
    void devolvidosContamNoRanking() {
        // Refatoração tem 1 empréstimo devolvido e 1 ativo: continua em primeiro.
        assertEquals("Refatoração", biblioteca.relatorios().itensMaisEmprestados(1).get(0).titulo());
    }

    @Test
    @DisplayName("no dia previsto ainda não há usuário com atraso")
    void noDiaPrevistoSemAtraso() {
        assertTrue(biblioteca.relatorios().usuariosComAtraso(DIA_PREVISTO).isEmpty());
    }

    @Test
    @DisplayName("no dia seguinte, os dois usuários com empréstimo vencido aparecem, em ordem de matrícula")
    void noDiaSeguinteEmOrdemDeMatricula() {
        List<UsuarioView> atrasados = biblioteca.relatorios().usuariosComAtraso(DIA_SEGUINTE);

        assertEquals(2, atrasados.size());
        assertEquals("2026001", atrasados.get(0).matricula());
        assertEquals("2026002", atrasados.get(1).matricula());
    }

    @Test
    @DisplayName("casos-limite: usuário com dois empréstimos vencidos aparece uma vez só")
    void usuarioComDoisAtrasosAparecePorUmaVez() {
        // Ana tem T-1 e T-4 vencidos (T-2 já foi devolvido e não conta).
        long aparicoesDaAna = biblioteca.relatorios().usuariosComAtraso(DIA_SEGUINTE).stream()
                .filter(u -> u.matricula().equals("2026001"))
                .count();

        assertEquals(1, aparicoesDaAna);
    }

    @Test
    @DisplayName("data nula em usuariosComAtraso é DadosInvalidos")
    void dataNulaInvalida() {
        assertThrows(DadosInvalidosException.class, () -> biblioteca.relatorios().usuariosComAtraso(null));
    }
}