package br.ufpb.dcx.poo.biblioteca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.ufpb.dcx.poo.biblioteca.contrato.Biblioteca;
import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;

/**
 * Relatórios emprestimosPorCategoria e taxaDeOcupacaoDoAcervo, pela Fábrica.
 * Datas fixas: os empréstimos são feitos na segunda, 2 de novembro de 2026.
 */
class RelatorioCategoriaEOcupacaoTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 2);

    private Biblioteca biblioteca;

    @BeforeEach
    void criarAcervoEUsuarios() throws BibliotecaException {
        biblioteca = Fabrica.novaBiblioteca();
        biblioteca.acervo().cadastrarItem("L1", "Refatoração", "Fowler", "livro", 2004);
        biblioteca.acervo().cadastrarItem("L2", "Código Limpo", "Martin", "Livro", 2009);
        biblioteca.acervo().cadastrarItem("J1", "Carcassonne", "Wrede", "jogo", 2000);
        biblioteca.acervo().adicionarExemplar("L1", "T-1");
        biblioteca.acervo().adicionarExemplar("L1", "T-2");
        biblioteca.acervo().adicionarExemplar("L2", "T-3");
        biblioteca.acervo().adicionarExemplar("J1", "J-1");
        biblioteca.usuarios().cadastrarUsuario("2026001", "Ana");
        biblioteca.usuarios().cadastrarUsuario("2026002", "Bruno");
    }

    /** Dois livros (um com "livro", outro com "Livro") e um jogo; um dos livros já devolvido. */
    private void criarEmprestimos() throws BibliotecaException {
        biblioteca.emprestimos().emprestar("T-1", "2026001", SEGUNDA);
        biblioteca.emprestimos().devolver("T-1", SEGUNDA);
        biblioteca.emprestimos().emprestar("T-3", "2026002", SEGUNDA);
        biblioteca.emprestimos().emprestar("J-1", "2026001", SEGUNDA);
    }

    @ParameterizedTest(name = "categoria {0} conta {1} empréstimo(s)")
    @CsvSource({"livro,2", "jogo,1"})
    @DisplayName("categorias com maiúsculas diferentes somam na mesma chave minúscula")
    void emprestimosPorCategoriaSomamCaixasDiferentes(String categoria, long quantidade) throws BibliotecaException {
        criarEmprestimos();

        Map<String, Long> porCategoria = biblioteca.relatorios().emprestimosPorCategoria();

        assertEquals(quantidade, porCategoria.get(categoria).longValue());
    }

    @Test
    @DisplayName("sem nenhum empréstimo, o relatório de categorias devolve mapa vazio")
    void semEmprestimosMapaVazio() {
        assertTrue(biblioteca.relatorios().emprestimosPorCategoria().isEmpty());
    }

    @Test
    @DisplayName("categoria cadastrada mas nunca emprestada não aparece no relatório")
    void categoriaSemEmprestimoNaoAparece() throws BibliotecaException {
        biblioteca.acervo().cadastrarItem("F1", "Filme Sem Empréstimo", "X", "filme", 2010);
        criarEmprestimos();

        Map<String, Long> porCategoria = biblioteca.relatorios().emprestimosPorCategoria();

        assertFalse(porCategoria.containsKey("filme"));
    }

    @Test
    @DisplayName("taxa de ocupação: emprestados sobre os exemplares em circulação")
    void taxaDeOcupacaoBasica() throws BibliotecaException {
        criarEmprestimos();
        // 4 exemplares em circulação; emprestados: T-3 e J-1. Taxa = 2/4.

        assertEquals(0.5, biblioteca.relatorios().taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("casos-limite: exemplar baixado sai do denominador da taxa")
    void baixadoSaiDoDenominador() throws BibliotecaException {
        criarEmprestimos();
        biblioteca.acervo().baixarExemplar("T-2");
        // 3 exemplares em circulação (T-1, T-3, J-1); emprestados: T-3 e J-1. Taxa = 2/3.

        assertEquals(2.0 / 3, biblioteca.relatorios().taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("casos-limite: sem exemplar em circulação a taxa é 0.0, e não divisão por zero")
    void semExemplarEmCirculacaoTaxaZero() throws BibliotecaException {
        biblioteca.acervo().baixarExemplar("T-1");
        biblioteca.acervo().baixarExemplar("T-2");
        biblioteca.acervo().baixarExemplar("T-3");
        biblioteca.acervo().baixarExemplar("J-1");

        assertEquals(0.0, biblioteca.relatorios().taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("relatórios só leem: chamá-los não muda itens, exemplares nem empréstimos")
    void relatoriosNaoAlteramOEstado() throws BibliotecaException {
        criarEmprestimos();
        ItemView antes = biblioteca.acervo().buscarItem("L1");
        Map<String, Long> categoriasAntes = biblioteca.relatorios().emprestimosPorCategoria();
        double taxaAntes = biblioteca.relatorios().taxaDeOcupacaoDoAcervo();

        biblioteca.relatorios().emprestimosPorCategoria();
        biblioteca.relatorios().taxaDeOcupacaoDoAcervo();

        assertEquals(antes, biblioteca.acervo().buscarItem("L1"));
        assertEquals(categoriasAntes, biblioteca.relatorios().emprestimosPorCategoria());
        assertEquals(taxaAntes, biblioteca.relatorios().taxaDeOcupacaoDoAcervo(), 1e-9);
    }
}