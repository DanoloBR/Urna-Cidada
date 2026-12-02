package processo;

import java.util.Objects;

public final class Voto {
    public static final String VOTO_VALIDO = "Voto Valido";
    public static final String VOTO_BRANCO = "Voto Branco";
    public static final String VOTO_NULO = "Voto Nulo";

    private final Cargo cargo;
    private final int numeroDigitado;
    private final boolean candidatoCadastrado;
    private final String statusVoto;

    // Classifica o número pela quantidade de dígitos; a urna valida se há candidato.
    public Voto(Cargo cargo, int numeroDigitado) {
        this(cargo, numeroDigitado, true);
    }

    // A urna informa se o número pertence a um candidato cadastrado neste cargo.
    public Voto(Cargo cargo, int numeroDigitado, boolean candidatoCadastrado) {
        this.cargo = Objects.requireNonNull(cargo, "O cargo é obrigatório");
        this.numeroDigitado = numeroDigitado;
        this.candidatoCadastrado = candidatoCadastrado;
        this.statusVoto = definirStatus();
    }

    
    public Voto(Cargo cargo) {
        this(cargo, 0, false);
    }

    public String definirStatus() {
        if (numeroDigitado == -1) {
            return VOTO_BRANCO;
        }
        if (numeroDigitado <= 0
                || String.valueOf(numeroDigitado).length() != cargo.getDigito()
                || !candidatoCadastrado) {
            return VOTO_NULO;
        }
        return VOTO_VALIDO;
    }

    public Cargo getCargo() {
        return cargo;
    }

    public int getNumeroDigitado() {
        return numeroDigitado;
    }

    public String getStatusVoto() {
        return statusVoto;
    }
}
