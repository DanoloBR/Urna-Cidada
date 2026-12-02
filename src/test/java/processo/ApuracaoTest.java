package processo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class ApuracaoTest {
    @Test
    void agrupaVotosValidosBrancosNulosECandidatosSemVotos() {
        Cargo cargo = new CargoMajoritario("Presidente", 2);
        cargo.adicionarCandidato(new Candidato("Ana Silva", 13, "ABC"));
        cargo.adicionarCandidato(new Candidato("Bia Souza", 27, "XYZ"));

        List<Apuracao.ResultadoCargo> resultados = Apuracao.contar(List.of(cargo), List.of(
                new Apuracao.RegistroVoto("Presidente", 13, Voto.VOTO_VALIDO),
                new Apuracao.RegistroVoto("Presidente", 13, Voto.VOTO_VALIDO),
                new Apuracao.RegistroVoto("Presidente", 27, Voto.VOTO_VALIDO),
                new Apuracao.RegistroVoto("Presidente", -1, Voto.VOTO_BRANCO),
                new Apuracao.RegistroVoto("Presidente", 0, Voto.VOTO_NULO)));

        Apuracao.ResultadoCargo resultado = resultados.get(0);
        assertEquals(2, resultado.candidatos().size());
        assertEquals("Ana Silva", resultado.candidatos().get(0).nome());
        assertEquals(2, resultado.candidatos().get(0).votos());
        assertEquals("Bia Souza", resultado.candidatos().get(1).nome());
        assertEquals(1, resultado.candidatos().get(1).votos());
        assertEquals(3, resultado.votosValidos());
        assertEquals(1, resultado.votosBrancos());
        assertEquals(1, resultado.votosNulos());
        assertEquals(5, resultado.totalRegistrado());
    }

    @Test
    void preservaVotosDeNumeroValidoSemCandidatoNoCadastroAtual() {
        Cargo cargo = new CargoMajoritario("Presidente", 2);

        Apuracao.ResultadoCargo resultado = Apuracao.contar(List.of(cargo), List.of(
                new Apuracao.RegistroVoto("Presidente", 13, Voto.VOTO_VALIDO))).get(0);

        assertEquals(1, resultado.votosValidos());
        assertEquals(13, resultado.candidatos().get(0).numero());
        assertEquals(1, resultado.candidatos().get(0).votos());
    }
}
