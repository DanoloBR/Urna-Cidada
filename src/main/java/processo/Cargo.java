package processo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public abstract class Cargo {
    private final String nome;
    private final int digito;
    private final List<Candidato> candidatos = new ArrayList<>();

    protected Cargo(String nome, int digito) {
        this.nome = Objects.requireNonNull(nome, "O nome do cargo é obrigatório").trim();
        if (this.nome.isEmpty() || this.nome.contains("/")) {
            throw new IllegalArgumentException("Informe um nome de cargo válido");
        }
        if (digito < 1 || digito > 9) {
            throw new IllegalArgumentException("A quantidade de dígitos deve estar entre 1 e 9");
        }
        this.digito = digito;
    }

    public String getNome() {
        return nome;
    }

    public int getDigito() {
        return digito;
    }

    public abstract String getTipoCargo();

    public void adicionarCandidato(Candidato candidato) {
        Objects.requireNonNull(candidato, "O candidato é obrigatório");
        if (String.valueOf(candidato.getNumero()).length() != digito) {
            throw new IllegalArgumentException("O número do candidato deve ter " + digito + " dígitos");
        }
        if (buscarCandidatoPorNumero(candidato.getNumero()).isPresent()) {
            throw new IllegalArgumentException("Já existe um candidato com esse número neste cargo");
        }
        candidatos.add(candidato);
    }

    public Optional<Candidato> buscarCandidatoPorNumero(int numero) {
        return candidatos.stream()
                .filter(candidato -> candidato.getNumero() == numero)
                .findFirst();
    }

    public List<Candidato> getCandidatos() {
        return List.copyOf(candidatos);
    }
}
