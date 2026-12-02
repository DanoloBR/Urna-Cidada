package app;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.SwingUtilities;

import config.FirebaseService;
import controle.UrnaController;
import processo.Cargo;
import view.TelaUrna;

public final class App {
    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(App::iniciar);
    }

    private static void iniciar() {
        JFrame carregamento = new JFrame("Urna Cidadã");
        carregamento.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        JLabel mensagem = new JLabel("Conectando ao Firestore e carregando a eleição...", SwingConstants.CENTER);
        mensagem.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 32, 24, 32));
        carregamento.add(mensagem, BorderLayout.CENTER);
        carregamento.setMinimumSize(new Dimension(440, 120));
        carregamento.pack();
        carregamento.setLocationRelativeTo(null);
        carregamento.setVisible(true);

        new SwingWorker<List<Cargo>, Void>() {
            @Override
            protected List<Cargo> doInBackground() throws Exception {
                FirebaseService.initialize();
                List<Cargo> cargos = FirebaseService.carregarCargos();
                if (cargos.isEmpty()) {
                    throw new IllegalStateException("Nenhum cargo foi cadastrado na coleção 'cargos' do Firestore.");
                }
                List<String> cargosSemCandidatos = cargos.stream()
                        .filter(cargo -> cargo.getCandidatos().isEmpty())
                        .map(Cargo::getNome)
                        .toList();
                if (!cargosSemCandidatos.isEmpty()) {
                    throw new IllegalStateException("Confira os candidatos destes cargos no Firestore: "
                            + String.join(", ", cargosSemCandidatos)
                            + ". Cada documento precisa ter o campo 'candidatos' como Array de mapas.");
                }
                return cargos;
            }

            @Override
            protected void done() {
                carregamento.dispose();
                try {
                    List<Cargo> cargos = get();
                    new TelaUrna(new UrnaController(cargos)).setVisible(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarErro("A inicialização foi interrompida.");
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    mostrarErro("Não foi possível iniciar a urna. Confira o arquivo "
                            + "credencial/urna-cidada.json e os cargos e candidatos no Firestore.\n\n"
                            + causa.getMessage());
                    FirebaseService.close();
                }
            }
        }.execute();
    }

    private static void mostrarErro(String mensagem) {
        JOptionPane.showMessageDialog(null, mensagem, "Falha ao iniciar a urna", JOptionPane.ERROR_MESSAGE);
    }
}
