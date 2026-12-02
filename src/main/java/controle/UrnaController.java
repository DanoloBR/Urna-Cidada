package controle;

import java.util.List;
import java.util.Objects;

import processo.Candidato;
import processo.Cargo;
import processo.Voto;

public final class UrnaController {
    private final List<Cargo> cargos;
    private final StringBuilder numeroDigitado = new StringBuilder();
    private int cargoAtualIndex;
    private boolean votoBrancoSelecionado;
    private Voto votoPendente;

    public UrnaController(List<Cargo> cargos) {
        Objects.requireNonNull(cargos, "A lista de cargos é obrigatória");
        if (cargos.isEmpty()) {
            throw new IllegalArgumentException("A eleição precisa ter ao menos um cargo");
        }
        if (cargos.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("A lista não pode conter cargos nulos");
        }
        this.cargos = List.copyOf(cargos);
    }

    public void digitarNumero(String digito) {
        garantirVotacaoEmAndamento();
        if (digito == null || !digito.matches("[0-9]")) {
            throw new IllegalArgumentException("Digite apenas um algarismo de 0 a 9");
        }
        if (votoBrancoSelecionado) {
            corrigir();
        }
        if (numeroDigitado.length() < getCargoAtual().getDigito()) {
            numeroDigitado.append(digito);
            votoPendente = null;
        }
    }

    public void corrigir() {
        garantirVotacaoEmAndamento();
        numeroDigitado.setLength(0);
        votoBrancoSelecionado = false;
        votoPendente = null;
    }

    public void votarBranco() {
        garantirVotacaoEmAndamento();
        numeroDigitado.setLength(0);
        votoBrancoSelecionado = true;
        votoPendente = null;
    }

    /** Prepara o voto para persistência; o fluxo só avança após a gravação confirmar sucesso. */
    public Voto prepararVoto() {
        garantirVotacaoEmAndamento();
        if (votoPendente != null) {
            return votoPendente;
        }

        Cargo cargo = getCargoAtual();
        if (votoBrancoSelecionado) {
            votoPendente = new Voto(cargo, -1);
            return votoPendente;
        }

        int numero = numeroDigitado.isEmpty() ? 0 : Integer.parseInt(numeroDigitado.toString());
        boolean candidatoEncontrado = numeroDigitado.length() == cargo.getDigito()
                && cargo.buscarCandidatoPorNumero(numero).isPresent();
        votoPendente = new Voto(cargo, numero, candidatoEncontrado);
        return votoPendente;
    }

    public void avancarAposPersistencia() {
        garantirVotacaoEmAndamento();
        if (votoPendente == null) {
            throw new IllegalStateException("Prepare o voto antes de avançar para o próximo cargo");
        }
        cargoAtualIndex++;
        limparEntrada();
    }

    public void reiniciar() {
        cargoAtualIndex = 0;
        limparEntrada();
    }

    public Cargo getCargoAtual() {
        garantirVotacaoEmAndamento();
        return cargos.get(cargoAtualIndex);
    }

    public boolean isFinalizado() {
        return cargoAtualIndex >= cargos.size();
    }

    public int getEtapaAtual() {
        garantirVotacaoEmAndamento();
        return cargoAtualIndex + 1;
    }

    public int getTotalEtapas() {
        return cargos.size();
    }

    public List<Cargo> getCargos() {
        return cargos;
    }

    public EstadoVotacao getEstado() {
        if (isFinalizado()) {
            return new EstadoVotacao(null, "", null, "VOTAÇÃO CONCLUÍDA", true, false, false);
        }

        Cargo cargo = cargos.get(cargoAtualIndex);
        String numero = numeroDigitado.toString();
        Candidato candidato = null;
        String mensagem;

        if (votoBrancoSelecionado) {
            mensagem = "VOTO EM BRANCO";
        } else if (numero.isEmpty()) {
            mensagem = "DIGITE O NÚMERO DO CANDIDATO";
        } else if (numero.length() == cargo.getDigito()) {
            candidato = cargo.buscarCandidatoPorNumero(Integer.parseInt(numero)).orElse(null);
            mensagem = candidato == null
                    ? "NÚMERO NÃO ENCONTRADO — VOTO NULO"
                    : "CONFIRA O CANDIDATO E CONFIRME";
        } else {
            mensagem = "NÚMERO INCOMPLETO — VOTO NULO SE CONFIRMAR";
        }

        return new EstadoVotacao(cargo, numero, candidato, mensagem, false,
                votoBrancoSelecionado || !numero.isEmpty(), votoBrancoSelecionado);
    }

    private void limparEntrada() {
        numeroDigitado.setLength(0);
        votoBrancoSelecionado = false;
        votoPendente = null;
    }

    private void garantirVotacaoEmAndamento() {
        if (isFinalizado()) {
            throw new IllegalStateException("A votação já foi concluída");
        }
    }

    public record EstadoVotacao(
            Cargo cargo,
            String numeroDigitado,
            Candidato candidato,
            String mensagem,
            boolean finalizado,
            boolean podeConfirmar,
            boolean votoBranco) {
    }
}
