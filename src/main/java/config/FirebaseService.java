package config;

import java.io.FileInputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.WriteResult;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import com.google.auth.oauth2.GoogleCredentials;

import processo.Candidato;
import processo.Apuracao;
import processo.Cargo;
import processo.CargoMajoritario;
import processo.CargoProporcional;
import processo.Voto;

public final class FirebaseService {
    private static final Object LOCK = new Object();
    private static final String CAMINHO_CREDENCIAL = "credencial/urna-cidada.json";
    private static volatile Firestore db;

    public FirebaseService() {
    }

    public static void initialize() throws IOException {
        if (db != null) {
            return;
        }
        synchronized (LOCK) {
            if (db != null) {
                return;
            }

            FirebaseApp firebaseApp;
            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseOptions options;
                try (FileInputStream serviceAccount = new FileInputStream(CAMINHO_CREDENCIAL)) {
                    options = FirebaseOptions.builder()
                            .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                            .build();
                }
                firebaseApp = FirebaseApp.initializeApp(options);
            } else {
                firebaseApp = FirebaseApp.getInstance();
            }
            db = FirestoreClient.getFirestore(firebaseApp);
        }
    }

    public static ApiFuture<WriteResult> salvarCargo(Cargo cargo) {
        return salvarCargo(cargo, Integer.MAX_VALUE);
    }

    public static ApiFuture<WriteResult> salvarCargo(Cargo cargo, int ordem) {
        if (cargo == null) {
            throw new IllegalArgumentException("O cargo é obrigatório");
        }
        if (ordem < 0) {
            throw new IllegalArgumentException("A ordem do cargo não pode ser negativa");
        }

        Map<String, Object> dadosCargo = new HashMap<>();
        dadosCargo.put("nome", cargo.getNome());
        dadosCargo.put("digitos", cargo.getDigito());
        dadosCargo.put("tipo", normalizar(cargo.getTipoCargo()));
        dadosCargo.put("ordem", ordem);

        List<Map<String, Object>> candidatos = new ArrayList<>();
        for (Candidato candidato : cargo.getCandidatos()) {
            Map<String, Object> dadosCandidato = new HashMap<>();
            dadosCandidato.put("nome", candidato.getNome());
            dadosCandidato.put("numero", candidato.getNumero());
            dadosCandidato.put("partido", candidato.getPartido());
            if (!candidato.getFotoUrl().isBlank()) {
                dadosCandidato.put("fotoUrl", candidato.getFotoUrl());
            }
            candidatos.add(dadosCandidato);
        }
        dadosCargo.put("candidatos", candidatos);

        return getDb().collection("cargos").document(cargo.getNome()).set(dadosCargo);
    }

    /** Usa add() para que cada voto receba um identificador próprio no Firestore. */
    public static ApiFuture<DocumentReference> salvarVoto(Voto voto) {
        if (voto == null) {
            throw new IllegalArgumentException("O voto é obrigatório");
        }

        Map<String, Object> dadosVoto = new HashMap<>();
        dadosVoto.put("cargo", voto.getCargo().getNome());
        dadosVoto.put("tipoCargo", normalizar(voto.getCargo().getTipoCargo()));
        dadosVoto.put("numeroDigitado", voto.getNumeroDigitado());
        dadosVoto.put("statusVoto", voto.getStatusVoto());
        dadosVoto.put("registradoEm", com.google.cloud.firestore.FieldValue.serverTimestamp());
        return getDb().collection("votos").add(dadosVoto);
    }

    public static List<Cargo> carregarCargos() throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = getDb().collection("cargos").get().get();
        List<QueryDocumentSnapshot> documentos = new ArrayList<>(snapshot.getDocuments());
        documentos.sort(Comparator
                .comparingInt((QueryDocumentSnapshot documento) -> ordem(documento.get("ordem")))
                .thenComparing(Comparator.comparingInt(FirebaseService::digitos).reversed())
                .thenComparing(QueryDocumentSnapshot::getId));

        List<Cargo> cargos = new ArrayList<>();
        for (QueryDocumentSnapshot documento : documentos) {
            cargos.add(converterCargo(documento));
        }
        return List.copyOf(cargos);
    }

    /** Lê os votos persistidos e monta totais separados por cargo e candidato. */
    public static List<Apuracao.ResultadoCargo> carregarApuracao(List<Cargo> cargos)
            throws ExecutionException, InterruptedException {
        QuerySnapshot snapshot = getDb().collection("votos").get().get();
        List<Apuracao.RegistroVoto> registros = new ArrayList<>();
        for (QueryDocumentSnapshot documento : snapshot.getDocuments()) {
            Object numeroSalvo = documento.get("numeroDigitado");
            int numero = numeroSalvo instanceof Number valor ? valor.intValue() : 0;
            registros.add(new Apuracao.RegistroVoto(
                    documento.getString("cargo"),
                    numero,
                    documento.getString("statusVoto")));
        }
        return Apuracao.contar(cargos, registros);
    }

    private static Cargo converterCargo(QueryDocumentSnapshot documento) {
        Map<String, Object> dados = documento.getData();
        String nome = valorTexto(dados.get("nome"), documento.getId());
        Object digitosSalvos = dados.containsKey("digitos") ? dados.get("digitos") : dados.get("digito");
        if (!(digitosSalvos instanceof Number digitos)) {
            throw new IllegalStateException("O cargo '" + nome + "' não possui a quantidade de dígitos configurada");
        }

        String tipo = normalizar(valorTexto(dados.get("tipo"), nome));
        Cargo cargo;
        if (tipo.contains("proporcional") || tipo.contains("vereador")) {
            cargo = new CargoProporcional(nome, digitos.intValue());
        } else if (tipo.contains("majoritario") || tipo.contains("presidente")
                || tipo.contains("prefeito") || tipo.contains("governador") || tipo.contains("senador")) {
            cargo = new CargoMajoritario(nome, digitos.intValue());
        } else {
            throw new IllegalStateException("O cargo '" + nome + "' precisa ser do tipo majoritário ou proporcional");
        }

        Object candidatosSalvos = dados.get("candidatos");
        if (candidatosSalvos instanceof List<?> lista) {
            for (Object item : lista) {
                if (!(item instanceof Map<?, ?> candidatoSalvo)) {
                    throw new IllegalStateException("Há um candidato inválido cadastrado no cargo '" + nome + "'");
                }
                Object numeroSalvo = candidatoSalvo.get("numero");
                if (!(numeroSalvo instanceof Number numero)) {
                    throw new IllegalStateException("Há candidato sem número cadastrado no cargo '" + nome + "'");
                }
                cargo.adicionarCandidato(new Candidato(
                        valorTexto(candidatoSalvo.get("nome"), ""),
                        numero.intValue(),
                        valorTexto(candidatoSalvo.get("partido"), ""),
                        valorTexto(candidatoSalvo.get("fotoUrl"), "")));
            }
        }
        return cargo;
    }

    private static String valorTexto(Object valor, String alternativa) {
        return valor instanceof String texto && !texto.isBlank() ? texto.trim() : alternativa;
    }

    private static int ordem(Object valor) {
        return valor instanceof Number numero ? numero.intValue() : Integer.MAX_VALUE;
    }

    private static int digitos(QueryDocumentSnapshot documento) {
        Object valor = documento.contains("digitos") ? documento.get("digitos") : documento.get("digito");
        return valor instanceof Number numero ? numero.intValue() : 0;
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    public static Firestore getDb() {
        Firestore instancia = db;
        if (instancia == null) {
            throw new IllegalStateException("O Firebase ainda não foi inicializado");
        }
        return instancia;
    }

    public static void close() {
        Firestore instancia = db;
        if (instancia != null) {
            try {
                instancia.close();
            } catch (Exception e) {
                System.err.println("Não foi possível encerrar a conexão com o Firestore: " + e.getMessage());
            } finally {
                db = null;
            }
        }
    }
}
