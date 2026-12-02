package controle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import processo.Candidato;
import processo.Cargo;
import processo.CargoMajoritario;
import processo.CargoProporcional;
import processo.Voto;

class UrnaControllerTest {
    private CargoProporcional vereador;
    private CargoMajoritario presidente;
    private UrnaController controller;

    @BeforeEach
    void prepararEleicao() {
        vereador = new CargoProporcional("Vereador", 5);
        vereador.adicionarCandidato(new Candidato("Ana Silva", 12345, "ABC"));
        presidente = new CargoMajoritario("Presidente", 2);
        presidente.adicionarCandidato(new Candidato("João Souza", 13, "XYZ"));
        controller = new UrnaController(List.of(vereador, presidente));
    }

    @Test
    void candidatoSoApareceQuandoTodosOsDigitosForamInformados() {
        controller.digitarNumero("1");
        controller.digitarNumero("2");
        assertNull(controller.getEstado().candidato());

        controller.digitarNumero("3");
        controller.digitarNumero("4");
        controller.digitarNumero("5");

        assertEquals("12345", controller.getEstado().numeroDigitado());
        assertEquals("Ana Silva", controller.getEstado().candidato().getNome());
    }

    @Test
    void votoValidoNaoAvancaAntesDaPersistencia() {
        digitar("12345");

        Voto voto = controller.prepararVoto();

        assertEquals(Voto.VOTO_VALIDO, voto.getStatusVoto());
        assertEquals(vereador, controller.getCargoAtual());
        assertFalse(controller.isFinalizado());

        controller.avancarAposPersistencia();
        assertEquals(presidente, controller.getCargoAtual());
    }

    @Test
    void numeroInexistenteEEntradaIncompletaGeramVotoNulo() {
        digitar("99999");
        assertEquals(Voto.VOTO_NULO, controller.prepararVoto().getStatusVoto());

        controller.corrigir();
        digitar("12");
        assertEquals(Voto.VOTO_NULO, controller.prepararVoto().getStatusVoto());
    }

    @Test
    void brancoPodeSerCorrigidoAntesDaConfirmacao() {
        controller.votarBranco();
        assertTrue(controller.getEstado().votoBranco());
        assertEquals(Voto.VOTO_BRANCO, controller.prepararVoto().getStatusVoto());

        controller.corrigir();
        assertFalse(controller.getEstado().votoBranco());
        assertEquals("", controller.getEstado().numeroDigitado());
    }

    @Test
    void corrigirLimpaDigitosEReiniciarVoltaAoPrimeiroCargo() {
        digitar("12");
        controller.corrigir();
        assertEquals("", controller.getEstado().numeroDigitado());

        digitar("12345");
        controller.prepararVoto();
        controller.avancarAposPersistencia();
        digitar("13");
        controller.prepararVoto();
        controller.avancarAposPersistencia();
        assertTrue(controller.getEstado().finalizado());

        controller.reiniciar();
        assertFalse(controller.getEstado().finalizado());
        assertEquals(vereador, controller.getCargoAtual());
        assertEquals("", controller.getEstado().numeroDigitado());
    }

    @Test
    void cargoRejeitaNumeroComTamanhoErradoOuRepetido() {
        assertThrows(IllegalArgumentException.class,
                () -> vereador.adicionarCandidato(new Candidato("Curto", 1234, "ABC")));
        assertThrows(IllegalArgumentException.class,
                () -> vereador.adicionarCandidato(new Candidato("Repetido", 12345, "XYZ")));
        assertEquals(1, vereador.getCandidatos().size());
        assertNotNull(vereador.buscarCandidatoPorNumero(12345).orElse(null));
    }

    private void digitar(String numero) {
        for (char digito : numero.toCharArray()) {
            controller.digitarNumero(Character.toString(digito));
        }
    }
}
