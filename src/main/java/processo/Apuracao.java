package processo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Apuracao {
    private Apuracao() {
    }

    public static List<ResultadoCargo> contar(List<Cargo> cargos, List<RegistroVoto> registros) {
        Map<String, ContagemCargo> contagens = new LinkedHashMap<>();
        for (Cargo cargo : cargos) {
            contagens.put(cargo.getNome(), new ContagemCargo(cargo));
        }

        for (RegistroVoto registro : registros) {
            if (registro == null || registro.cargo() == null || registro.status() == null) {
                continue;
            }
            ContagemCargo contagem = contagens.computeIfAbsent(registro.cargo(), ContagemCargo::new);
            switch (registro.status()) {
                case Voto.VOTO_VALIDO -> contagem.contarValido(registro.numeroDigitado());
                case Voto.VOTO_BRANCO -> contagem.brancos++;
                case Voto.VOTO_NULO -> contagem.nulos++;
                default -> {
                    // Vazio = Não entra
                }
            }
        }

        return contagens.values().stream().map(ContagemCargo::resultado).toList();
    }

    public record RegistroVoto(String cargo, int numeroDigitado, String status) {
    }

    public record ResultadoCandidato(String nome, String partido, int numero, long votos) {
    }

    public record ResultadoCargo(
            String nome,
            List<ResultadoCandidato> candidatos,
            long votosValidos,
            long votosBrancos,
            long votosNulos) {
        public ResultadoCargo {
            candidatos = List.copyOf(candidatos);
        }

        public long totalRegistrado() {
            return votosValidos + votosBrancos + votosNulos;
        }
    }

    private static final class ContagemCargo {
        private final String nome;
        private final Map<Integer, ContagemCandidato> candidatos = new LinkedHashMap<>();
        private long brancos;
        private long nulos;

        private ContagemCargo(Cargo cargo) {
            this.nome = cargo.getNome();
            for (Candidato candidato : cargo.getCandidatos()) {
                candidatos.put(candidato.getNumero(), new ContagemCandidato(
                        candidato.getNome(), candidato.getPartido(), candidato.getNumero()));
            }
        }

        private ContagemCargo(String nome) {
            this.nome = nome;
        }

        private void contarValido(int numero) {
            ContagemCandidato candidato = candidatos.computeIfAbsent(numero,
                    n -> new ContagemCandidato("Número " + n + " (cadastro atual ausente)", "", n));
            candidato.votos++;
        }

        private ResultadoCargo resultado() {
            List<ResultadoCandidato> resultadoCandidatos = new ArrayList<>();
            long validos = 0;
            for (ContagemCandidato candidato : candidatos.values()) {
                resultadoCandidatos.add(new ResultadoCandidato(
                        candidato.nome, candidato.partido, candidato.numero, candidato.votos));
                validos += candidato.votos;
            }
            return new ResultadoCargo(nome, resultadoCandidatos, validos, brancos, nulos);
        }
    }

    private static final class ContagemCandidato {
        private final String nome;
        private final String partido;
        private final int numero;
        private long votos;

        private ContagemCandidato(String nome, String partido, int numero) {
            this.nome = nome;
            this.partido = partido;
            this.numero = numero;
        }
    }
}
