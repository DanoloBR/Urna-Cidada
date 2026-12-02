package processo;

import java.util.Objects;

public final class Candidato {
    private final String nome;
    private final int numero;
    private final String partido;
    private final String fotoUrl;

    public Candidato(String nome, int numero, String partido) {
        this(nome, numero, partido, "");
    }

    public Candidato(String nome, int numero, String partido, String fotoUrl) {
        this.nome = Objects.requireNonNull(nome, "O nome do candidato é obrigatório").trim();
        this.partido = Objects.requireNonNull(partido, "O partido não pode ser nulo").trim();
        if (this.nome.isEmpty()) {
            throw new IllegalArgumentException("O nome do candidato é obrigatório");
        }
        if (numero <= 0) {
            throw new IllegalArgumentException("O número do candidato deve ser positivo");
        }
        this.numero = numero;
        this.fotoUrl = fotoUrl == null ? "" : fotoUrl.trim();
    }

    public String getNome() {
        return nome;
    }

    public int getNumero() {
        return numero;
    }

    public String getPartido() {
        return partido;
    }

    public String getFotoUrl() {
        return fotoUrl;
    }
}
