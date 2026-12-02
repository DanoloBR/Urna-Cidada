package view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.ImageIcon;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import com.google.cloud.firestore.DocumentReference;

import config.FirebaseService;
import controle.UrnaController;
import processo.Apuracao;
import processo.Candidato;
import processo.Voto;

/** Interface Swing da urna, atualizada exclusivamente na Event Dispatch Thread. */
public final class TelaUrna extends JFrame {
    private static final String TELA_VOTACAO = "votacao";
    private static final String TELA_FIM = "fim";
    private static final String TELA_APURACAO = "apuracao";
    private static final Color FUNDO = new Color(242, 244, 246);
    private static final Color TECLADO = new Color(35, 43, 52);
    private static final Color VERDE = new Color(31, 120, 75);
    private static final Color VERMELHO = new Color(170, 45, 45);

    private final UrnaController controller;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cartoes = new JPanel(cardLayout);
    private final JTextField visorNumero = new JTextField();
    private final JLabel faseAtual = new JLabel("", SwingConstants.CENTER);
    private final JLabel tituloCargo = new JLabel("", SwingConstants.CENTER);
    private final JLabel nomeCandidato = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel partidoCandidato = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel fotoCandidato = new JLabel("", SwingConstants.CENTER);
    private final JLabel mensagemEstado = new JLabel(" ", SwingConstants.CENTER);
    private final JCheckBox mostrarFoto = new JCheckBox("Mostrar foto do candidato", true);
    private final JButton botaoConfirmar = new JButton("CONFIRMA");
    private final JButton botaoAtualizarApuracao = new JButton("ATUALIZAR CONTAGEM");
    private final JButton botaoVoltarApuracao = new JButton("VOLTAR");
    private final JLabel estadoApuracao = new JLabel("A contagem inclui todos os registros da coleção votos.");
    private final DefaultTableModel modeloApuracao = new DefaultTableModel(
            new Object[] { "Cargo", "Candidato / situação", "Partido", "Número", "Votos" }, 0) {
        @Override
        public boolean isCellEditable(int linha, int coluna) {
            return false;
        }
    };
    private final JTable tabelaApuracao = new JTable(modeloApuracao);
    private final List<JButton> botoesEntrada = new ArrayList<>();
    private final Map<String, ImageIcon> fotosEmCache = new HashMap<>();
    private final SomTecla somTecla;
    private long geracaoFoto;
    private String urlFotoAtual;
    private boolean gravando;
    private boolean carregandoApuracao;

    public TelaUrna(UrnaController controller) {
        super("Urna Cidadã");
        this.controller = controller;
        if (!javax.swing.SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("A janela deve ser criada na Event Dispatch Thread");
        }
        somTecla = new SomTecla();

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(900, 580));
        setSize(1040, 660);
        setLocationRelativeTo(null);
        cartoes.add(criarTelaVotacao(), TELA_VOTACAO);
        cartoes.add(criarTelaFim(), TELA_FIM);
        cartoes.add(criarTelaApuracao(), TELA_APURACAO);
        setContentPane(cartoes);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evento) {
                if (gravando || carregandoApuracao) {
                    JOptionPane.showMessageDialog(TelaUrna.this,
                            gravando ? "Aguarde a confirmação da gravação deste voto."
                                    : "Aguarde o carregamento da apuração.",
                            "Operação em andamento", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                FirebaseService.close();
                somTecla.close();
                dispose();
            }
        });
        atualizarTela();
    }

    private JPanel criarTelaVotacao() {
        JPanel tela = new JPanel(new BorderLayout(18, 18));
        tela.setBackground(FUNDO);
        tela.setBorder(new EmptyBorder(20, 24, 24, 24));

        JLabel marca = new JLabel("URNA CIDADÃ", SwingConstants.CENTER);
        marca.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        tela.add(marca, BorderLayout.NORTH);

        JPanel colunas = new JPanel(new GridLayout(1, 2, 18, 0));
        colunas.setOpaque(false);
        colunas.add(criarVisor());
        colunas.add(criarTeclado());
        tela.add(colunas, BorderLayout.CENTER);
        return tela;
    }

    private JPanel criarVisor() {
        JPanel visor = new JPanel(new BorderLayout(12, 12));
        visor.setBackground(Color.WHITE);
        visor.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(210, 214, 219)),
                new EmptyBorder(28, 24, 28, 24)));

        JPanel cabecalho = new JPanel(new GridLayout(2, 1, 4, 4));
        cabecalho.setOpaque(false);
        faseAtual.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        faseAtual.setForeground(new Color(90, 98, 106));
        tituloCargo.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        cabecalho.add(faseAtual);
        cabecalho.add(tituloCargo);
        visor.add(cabecalho, BorderLayout.NORTH);

        JPanel dados = new JPanel();
        dados.setLayout(new BoxLayout(dados, BoxLayout.Y_AXIS));
        dados.setOpaque(false);
        JLabel rotuloNumero = new JLabel("NÚMERO", SwingConstants.CENTER);
        rotuloNumero.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        rotuloNumero.setAlignmentX(CENTER_ALIGNMENT);
        visorNumero.setEditable(false);
        visorNumero.setHorizontalAlignment(SwingConstants.CENTER);
        visorNumero.setFont(new Font(Font.MONOSPACED, Font.BOLD, 40));
        visorNumero.setBackground(new Color(248, 249, 250));
        visorNumero.setBorder(BorderFactory.createLineBorder(new Color(170, 176, 183), 2));
        visorNumero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JLabel rotuloCandidato = new JLabel("CANDIDATO", SwingConstants.CENTER);
        rotuloCandidato.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        rotuloCandidato.setAlignmentX(CENTER_ALIGNMENT);
        nomeCandidato.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 23));
        partidoCandidato.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        JPanel dadosCandidato = new JPanel(new GridLayout(2, 1, 4, 4));
        dadosCandidato.setOpaque(false);
        dadosCandidato.add(nomeCandidato);
        dadosCandidato.add(partidoCandidato);

        fotoCandidato.setPreferredSize(new Dimension(150, 160));
        fotoCandidato.setMinimumSize(new Dimension(150, 160));
        fotoCandidato.setOpaque(true);
        fotoCandidato.setBackground(new Color(248, 249, 250));
        fotoCandidato.setBorder(BorderFactory.createLineBorder(new Color(190, 196, 202)));
        fotoCandidato.setText("<html><center>FOTO DO<br>CANDIDATO</center></html>");
        JPanel cartaoCandidato = new JPanel(new BorderLayout(12, 0));
        cartaoCandidato.setOpaque(false);
        cartaoCandidato.add(fotoCandidato, BorderLayout.WEST);
        cartaoCandidato.add(dadosCandidato, BorderLayout.CENTER);
        cartaoCandidato.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));

        mostrarFoto.setOpaque(false);
        mostrarFoto.setAlignmentX(CENTER_ALIGNMENT);
        mostrarFoto.addActionListener(evento -> {
            fotoCandidato.setVisible(mostrarFoto.isSelected());
            if (mostrarFoto.isSelected()) {
                atualizarFoto(controller.getEstado().candidato());
            }
        });

        mensagemEstado.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        mensagemEstado.setBorder(new EmptyBorder(12, 4, 4, 4));
        mensagemEstado.setAlignmentX(CENTER_ALIGNMENT);

        dados.add(rotuloNumero);
        dados.add(Box.createVerticalStrut(5));
        dados.add(visorNumero);
        dados.add(Box.createVerticalStrut(10));
        dados.add(rotuloCandidato);
        dados.add(Box.createVerticalStrut(6));
        dados.add(cartaoCandidato);
        dados.add(Box.createVerticalStrut(4));
        dados.add(mostrarFoto);
        dados.add(Box.createVerticalStrut(4));
        dados.add(mensagemEstado);
        visor.add(dados, BorderLayout.CENTER);
        return visor;
    }

    private JPanel criarTeclado() {
        JPanel painel = new JPanel(new BorderLayout(0, 14));
        painel.setOpaque(false);

        JPanel numeros = new JPanel(new GridLayout(4, 3, 8, 8));
        numeros.setOpaque(false);
        for (int numero = 1; numero <= 9; numero++) {
            final String digito = Integer.toString(numero);
            JButton botao = criarBotaoTeclado(digito);
            botao.addActionListener(evento -> {
                somTecla.tocar();
                controller.digitarNumero(digito);
                atualizarTela();
            });
            numeros.add(botao);
        }
        numeros.add(new JLabel());
        JButton zero = criarBotaoTeclado("0");
        zero.addActionListener(evento -> {
            somTecla.tocar();
            controller.digitarNumero("0");
            atualizarTela();
        });
        numeros.add(zero);
        numeros.add(new JLabel());
        painel.add(numeros, BorderLayout.CENTER);

        JPanel acoes = new JPanel(new GridLayout(1, 3, 8, 0));
        acoes.setOpaque(false);
        JButton branco = new JButton("BRANCO");
        branco.setBackground(new Color(226, 229, 232));
        branco.addActionListener(evento -> {
            controller.votarBranco();
            atualizarTela();
        });
        JButton corrige = new JButton("CORRIGE");
        corrige.setBackground(new Color(237, 171, 50));
        corrige.addActionListener(evento -> {
            controller.corrigir();
            atualizarTela();
        });
        botaoConfirmar.setBackground(new Color(67, 142, 81));
        botaoConfirmar.setForeground(Color.WHITE);
        botaoConfirmar.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        botaoConfirmar.addActionListener(evento -> confirmarVoto());
        acoes.add(branco);
        acoes.add(corrige);
        acoes.add(botaoConfirmar);
        botoesEntrada.add(branco);
        botoesEntrada.add(corrige);
        botoesEntrada.add(botaoConfirmar);
        painel.add(acoes, BorderLayout.SOUTH);
        return painel;
    }

    private JButton criarBotaoTeclado(String texto) {
        JButton botao = new JButton(texto);
        botao.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        botao.setBackground(TECLADO);
        botao.setForeground(Color.WHITE);
        botao.setFocusPainted(false);
        botao.setPreferredSize(new Dimension(90, 70));
        botoesEntrada.add(botao);
        return botao;
    }

    private JPanel criarTelaFim() {
        JPanel tela = new JPanel(new BorderLayout(16, 16));
        tela.setBackground(FUNDO);
        tela.setBorder(new EmptyBorder(60, 80, 60, 80));
        JLabel mensagem = new JLabel("VOTAÇÃO DESTE ELEITOR CONCLUÍDA", SwingConstants.CENTER);
        mensagem.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 32));
        tela.add(mensagem, BorderLayout.CENTER);

        JPanel acoes = new JPanel(new GridLayout(1, 3, 12, 0));
        acoes.setOpaque(false);
        JButton apurar = new JButton("APURAR VOTOS");
        apurar.addActionListener(evento -> mostrarApuracao());
        JButton proximoEleitor = new JButton("PRÓXIMO ELEITOR");
        proximoEleitor.addActionListener(evento -> {
            controller.reiniciar();
            atualizarTela();
        });
        JButton sair = new JButton("SAIR");
        sair.addActionListener(evento -> {
            FirebaseService.close();
            somTecla.close();
            dispose();
        });
        acoes.add(apurar);
        acoes.add(proximoEleitor);
        acoes.add(sair);
        tela.add(acoes, BorderLayout.SOUTH);
        return tela;
    }

    private JPanel criarTelaApuracao() {
        JPanel tela = new JPanel(new BorderLayout(12, 12));
        tela.setBackground(FUNDO);
        tela.setBorder(new EmptyBorder(24, 28, 24, 28));

        JLabel titulo = new JLabel("APURAÇÃO DE VOTOS", SwingConstants.CENTER);
        titulo.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        tela.add(titulo, BorderLayout.NORTH);

        tabelaApuracao.setFillsViewportHeight(true);
        tabelaApuracao.setRowHeight(28);
        tela.add(new JScrollPane(tabelaApuracao), BorderLayout.CENTER);

        JPanel rodape = new JPanel(new BorderLayout(12, 8));
        rodape.setOpaque(false);
        estadoApuracao.setBorder(new EmptyBorder(4, 4, 4, 4));
        rodape.add(estadoApuracao, BorderLayout.CENTER);
        JPanel botoes = new JPanel(new GridLayout(1, 2, 10, 0));
        botoes.setOpaque(false);
        botaoAtualizarApuracao.addActionListener(evento -> carregarApuracao());
        botaoVoltarApuracao.addActionListener(evento -> cardLayout.show(cartoes, TELA_FIM));
        botoes.add(botaoAtualizarApuracao);
        botoes.add(botaoVoltarApuracao);
        rodape.add(botoes, BorderLayout.SOUTH);
        tela.add(rodape, BorderLayout.SOUTH);
        return tela;
    }

    private void mostrarApuracao() {
        cardLayout.show(cartoes, TELA_APURACAO);
        carregarApuracao();
    }

    private void carregarApuracao() {
        if (carregandoApuracao) {
            return;
        }
        carregandoApuracao = true;
        botaoAtualizarApuracao.setEnabled(false);
        botaoVoltarApuracao.setEnabled(false);
        estadoApuracao.setForeground(Color.DARK_GRAY);
        estadoApuracao.setText("Carregando votos registrados no Firestore...");

        new SwingWorker<List<Apuracao.ResultadoCargo>, Void>() {
            @Override
            protected List<Apuracao.ResultadoCargo> doInBackground() throws Exception {
                return FirebaseService.carregarApuracao(controller.getCargos());
            }

            @Override
            protected void done() {
                carregandoApuracao = false;
                botaoAtualizarApuracao.setEnabled(true);
                botaoVoltarApuracao.setEnabled(true);
                try {
                    List<Apuracao.ResultadoCargo> resultados = get();
                    modeloApuracao.setRowCount(0);
                    long totalRegistros = 0;
                    for (Apuracao.ResultadoCargo resultado : resultados) {
                        for (Apuracao.ResultadoCandidato candidato : resultado.candidatos()) {
                            modeloApuracao.addRow(new Object[] {
                                    resultado.nome(), candidato.nome(), candidato.partido(),
                                    candidato.numero(), candidato.votos()
                            });
                        }
                        modeloApuracao.addRow(new Object[] {
                                resultado.nome(), "VOTOS VÁLIDOS", "", "", resultado.votosValidos()
                        });
                        modeloApuracao.addRow(new Object[] {
                                resultado.nome(), "VOTOS EM BRANCO", "", "", resultado.votosBrancos()
                        });
                        modeloApuracao.addRow(new Object[] {
                                resultado.nome(), "VOTOS NULOS", "", "", resultado.votosNulos()
                        });
                        modeloApuracao.addRow(new Object[] {
                                resultado.nome(), "TOTAL REGISTRADO", "", "", resultado.totalRegistrado()
                        });
                        totalRegistros += resultado.totalRegistrado();
                    }
                    estadoApuracao.setText("Contagem atualizada: " + totalRegistros
                            + " registros de voto somados entre todos os cargos. "
                            + "A tabela separa os totais de cada cargo.");
                    if (totalRegistros == 0) {
                        estadoApuracao.setText("Ainda não há votos registrados na coleção votos.");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarFalhaApuracao("O carregamento da apuração foi interrompido.");
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    mostrarFalhaApuracao("Não foi possível carregar os votos: " + causa.getMessage());
                }
            }
        }.execute();
    }

    private void mostrarFalhaApuracao(String mensagem) {
        estadoApuracao.setForeground(VERMELHO);
        estadoApuracao.setText(mensagem);
        JOptionPane.showMessageDialog(this, mensagem, "Falha ao carregar apuração", JOptionPane.ERROR_MESSAGE);
    }

    private void atualizarTela() {
        UrnaController.EstadoVotacao estado = controller.getEstado();
        if (estado.finalizado()) {
            cardLayout.show(cartoes, TELA_FIM);
            return;
        }

        faseAtual.setText("ETAPA " + controller.getEtapaAtual() + " DE " + controller.getTotalEtapas());
        tituloCargo.setText("VOTO PARA " + estado.cargo().getNome().toUpperCase(Locale.ROOT));
        visorNumero.setText(estado.votoBranco() ? "BRANCO" : estado.numeroDigitado());
        atualizarFoto(estado.candidato());
        if (estado.candidato() == null) {
            nomeCandidato.setText(" ");
            partidoCandidato.setText(" ");
        } else {
            nomeCandidato.setText(estado.candidato().getNome());
            partidoCandidato.setText("Partido: " + estado.candidato().getPartido());
        }

        mensagemEstado.setText(estado.mensagem());
        mensagemEstado.setForeground(estado.votoBranco()
                ? new Color(120, 86, 20)
                : estado.candidato() != null ? VERDE
                        : estado.numeroDigitado().isEmpty() ? Color.DARK_GRAY : VERMELHO);
        botaoConfirmar.setEnabled(!gravando && estado.podeConfirmar());
        for (JButton botao : botoesEntrada) {
            if (botao != botaoConfirmar) {
                botao.setEnabled(!gravando);
            }
        }
        cardLayout.show(cartoes, TELA_VOTACAO);
    }

    private void atualizarFoto(Candidato candidato) {
        if (!mostrarFoto.isSelected()) {
            fotoCandidato.setVisible(false);
            return;
        }
        fotoCandidato.setVisible(true);

        String fotoUrl = candidato == null ? "" : candidato.getFotoUrl();
        if (fotoUrl.isBlank()) {
            geracaoFoto++;
            urlFotoAtual = null;
            fotoCandidato.setIcon(null);
            fotoCandidato.setText("<html><center>FOTO DO<br>CANDIDATO</center></html>");
            return;
        }
        if (fotoUrl.equals(urlFotoAtual)) {
            return;
        }

        urlFotoAtual = fotoUrl;
        long pedido = ++geracaoFoto;
        ImageIcon fotoEmCache = fotosEmCache.get(fotoUrl);
        if (fotoEmCache != null) {
            fotoCandidato.setIcon(fotoEmCache);
            fotoCandidato.setText("");
            return;
        }

        fotoCandidato.setIcon(null);
        fotoCandidato.setText("Carregando...");
        new SwingWorker<ImageIcon, Void>() {
            @Override
            protected ImageIcon doInBackground() throws Exception {
                BufferedImage original = carregarImagem(fotoUrl);
                if (original == null) {
                    throw new IllegalArgumentException("O endereço não contém uma imagem compatível");
                }

                double escala = Math.min(150.0 / original.getWidth(), 160.0 / original.getHeight());
                int largura = Math.max(1, (int) (original.getWidth() * escala));
                int altura = Math.max(1, (int) (original.getHeight() * escala));
                Image miniatura = original.getScaledInstance(largura, altura, Image.SCALE_SMOOTH);
                return new ImageIcon(miniatura);
            }

            @Override
            protected void done() {
                if (pedido != geracaoFoto) {
                    return;
                }
                try {
                    ImageIcon foto = get();
                    fotosEmCache.put(fotoUrl, foto);
                    fotoCandidato.setIcon(foto);
                    fotoCandidato.setText("");
                } catch (Exception e) {
                    fotoCandidato.setIcon(null);
                    fotoCandidato.setText("Foto indisponível");
                    System.err.println("Não foi possível carregar a foto '" + fotoUrl + "': " + e.getMessage());
                }
            }
        }.execute();
    }

    private BufferedImage carregarImagem(String fotoUrl) throws Exception {
        String caminhoFoto = fotoUrl.trim().replace('\\', '/');
        if (caminhoFoto.regionMatches(true, 0, "http://", 0, 7)
                || caminhoFoto.regionMatches(true, 0, "https://", 0, 8)) {
            URI uri = URI.create(caminhoFoto);
            URLConnection conexao = uri.toURL().openConnection();
            conexao.setConnectTimeout(5000);
            conexao.setReadTimeout(5000);
            try (InputStream fluxo = conexao.getInputStream()) {
                return ImageIO.read(fluxo);
            }
        }

        int pastaFotos = caminhoFoto.lastIndexOf("fotos-candidatos/");
        if (pastaFotos >= 0) {
            caminhoFoto = caminhoFoto.substring(pastaFotos);
        } else if (!caminhoFoto.contains("/") && !caminhoFoto.contains(":")) {
            caminhoFoto = "fotos-candidatos/" + caminhoFoto;
        } else {
            throw new IllegalArgumentException(
                    "Use fotos-candidatos/nome-da-foto.jpg, apenas o nome do arquivo ou uma URL HTTP/HTTPS");
        }

        if (caminhoFoto.contains("..")) {
            throw new IllegalArgumentException("O caminho da foto local é inválido");
        }

        String nomeArquivo = caminhoFoto.substring("fotos-candidatos/".length());
        BufferedImage fotoExterna = procurarFoto(Path.of("fotos-candidatos"), nomeArquivo);
        if (fotoExterna != null) {
            return fotoExterna;
        }

        BufferedImage fotoDoProjeto = procurarFoto(
                Path.of("src", "main", "resources", "fotos-candidatos"), nomeArquivo);
        if (fotoDoProjeto != null) {
            return fotoDoProjeto;
        }

        try (InputStream recurso = TelaUrna.class.getResourceAsStream("/" + caminhoFoto)) {
            if (recurso != null) {
                return ImageIO.read(recurso);
            }
        }
        throw new IllegalArgumentException("A foto local não foi encontrada: " + caminhoFoto);
    }

    private BufferedImage procurarFoto(Path pastaFotos, String nomeArquivo) throws Exception {
        Path raiz = pastaFotos.toAbsolutePath().normalize();
        Path arquivo = raiz.resolve(nomeArquivo).normalize();
        if (!arquivo.startsWith(raiz)) {
            throw new IllegalArgumentException("A foto precisa ficar dentro da pasta fotos-candidatos");
        }
        return Files.isRegularFile(arquivo) ? ImageIO.read(arquivo.toFile()) : null;
    }

    private void confirmarVoto() {
        if (gravando) {
            return;
        }
        Voto voto = controller.prepararVoto();
        gravando = true;
        mensagemEstado.setText("REGISTRANDO VOTO...");
        mensagemEstado.setForeground(Color.DARK_GRAY);
        atualizarTela();
        mensagemEstado.setText("REGISTRANDO VOTO...");

        new SwingWorker<DocumentReference, Void>() {
            @Override
            protected DocumentReference doInBackground() throws Exception {
                return FirebaseService.salvarVoto(voto).get();
            }

            @Override
            protected void done() {
                gravando = false;
                try {
                    get();
                    controller.avancarAposPersistencia();
                    atualizarTela();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    falhaAoGravar("A gravação foi interrompida. O voto continua nesta tela.");
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    falhaAoGravar("Não foi possível confirmar a gravação. Verifique a conexão e tente novamente.\n"
                            + causa.getMessage());
                }
            }
        }.execute();
    }

    private void falhaAoGravar(String mensagem) {
        atualizarTela();
        mensagemEstado.setText("FALHA AO REGISTRAR — TENTE NOVAMENTE");
        mensagemEstado.setForeground(VERMELHO);
        JOptionPane.showMessageDialog(this, mensagem, "Falha ao registrar voto", JOptionPane.ERROR_MESSAGE);
    }
}
