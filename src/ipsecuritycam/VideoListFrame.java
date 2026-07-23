package ipsecuritycam;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import uk.co.caprica.vlcj.player.base.MediaPlayer;
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter;
import uk.co.caprica.vlcj.player.component.EmbeddedMediaPlayerComponent;

/**
 * Tela que lista os vídeos gravados em um diretório e permite reproduzi-los
 * com controles de iniciar/pausar, avançar, retroceder, velocidade de
 * exibição e captura de tela.
 */
public class VideoListFrame extends JFrame {

    private String diretorioVideos;
    private final JfIpSecurityCam gravador;
    private final DefaultListModel<File> listModel = new DefaultListModel<>();
    private final JList<File> listaVideos = new JList<>(listModel);
    private final EmbeddedMediaPlayerComponent mediaPlayerComponent = new EmbeddedMediaPlayerComponent();
    private final JButton btnPlayPause = new JButton("Reproduzir");
    private final JComboBox<Double> comboVelocidade = new JComboBox<>(new Double[]{0.5, 1.0, 1.25, 1.5, 2.0});
    private final JSlider sliderPosicao = new JSlider(0, 1000, 0);
    private final JLabel labelTempo = new JLabel("00:00 / 00:00");
    private final JLabel labelStatusGravacao = new JLabel("○ Gravação parada");
    private JMenuItem itemIniciarGravacao;
    private JMenuItem itemPararGravacao;
    private JButton btnIniciarGravacao;
    private JButton btnPararGravacao;
    private File videoAtual;

    public VideoListFrame(String diretorioVideos, JfIpSecurityCam gravador) {
        this.diretorioVideos = diretorioVideos;
        this.gravador = gravador;
        setTitle("Vídeos Salvos");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        setJMenuBar(criarMenuBar());
        initUi();
        carregarVideos();
        atualizarStatusGravacao();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                mediaPlayerComponent.mediaPlayer().controls().stop();
                mediaPlayerComponent.release();
                gravador.pararGravacao();
            }
        });
    }

    private JMenuBar criarMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu menuGravacao = new JMenu("Gravação");

        itemIniciarGravacao = new JMenuItem("Iniciar Gravação");
        itemIniciarGravacao.addActionListener(e -> iniciarGravacao());
        menuGravacao.add(itemIniciarGravacao);

        itemPararGravacao = new JMenuItem("Parar Gravação");
        itemPararGravacao.addActionListener(e -> pararGravacao());
        menuGravacao.add(itemPararGravacao);

        menuGravacao.addSeparator();

        JMenuItem itemConfiguracoes = new JMenuItem("Configurações...");
        itemConfiguracoes.addActionListener(e -> abrirConfiguracoes());
        menuGravacao.add(itemConfiguracoes);

        menuBar.add(menuGravacao);
        return menuBar;
    }

    private void abrirConfiguracoes() {
        ConfigDialog dialog = new ConfigDialog(this, gravador);
        dialog.setVisible(true);
        // A pasta pode ter mudado nas Configurações: atualiza a lista para refletir a pasta atual.
        diretorioVideos = gravador.getDir();
        carregarVideos();
    }

    private void iniciarGravacao() {
        gravador.iniciarGravacao(() -> SwingUtilities.invokeLater(this::atualizarStatusGravacao));
        atualizarStatusGravacao();
    }

    private void pararGravacao() {
        gravador.pararGravacao();
        atualizarStatusGravacao();
    }

    private void atualizarStatusGravacao() {
        boolean gravando = gravador.isGravando();
        itemIniciarGravacao.setEnabled(!gravando);
        itemPararGravacao.setEnabled(gravando);
        btnIniciarGravacao.setEnabled(!gravando);
        btnPararGravacao.setEnabled(gravando);
        labelStatusGravacao.setText(gravando ? "● Gravando" : "○ Gravação parada");
        labelStatusGravacao.setForeground(gravando ? new java.awt.Color(200, 0, 0) : java.awt.Color.GRAY);
    }

    private void initUi() {
        setLayout(new BorderLayout());

        JPanel painelTopo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        painelTopo.add(labelStatusGravacao);
        add(painelTopo, BorderLayout.NORTH);

        listaVideos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaVideos.setCellRenderer(new VideoCellRenderer());
        listaVideos.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    reproduzirSelecionado();
                }
            }
        });
        JScrollPane scrollLista = new JScrollPane(listaVideos);
        scrollLista.setPreferredSize(new Dimension(280, 0));

        btnIniciarGravacao = new JButton("Iniciar Gravação");
        btnIniciarGravacao.addActionListener(e -> iniciarGravacao());
        btnPararGravacao = new JButton("Parar Gravação");
        btnPararGravacao.addActionListener(e -> pararGravacao());

        JButton btnAtualizar = new JButton("Atualizar lista");
        btnAtualizar.addActionListener(e -> carregarVideos());
        JButton btnReproduzir = new JButton("Reproduzir selecionado");
        btnReproduzir.addActionListener(e -> reproduzirSelecionado());
        JPanel painelBotoesLista = new JPanel(new java.awt.GridLayout(4, 1));
        painelBotoesLista.add(btnIniciarGravacao);
        painelBotoesLista.add(btnPararGravacao);
        painelBotoesLista.add(btnAtualizar);
        painelBotoesLista.add(btnReproduzir);

        JPanel painelEsquerdo = new JPanel(new BorderLayout());
        painelEsquerdo.add(scrollLista, BorderLayout.CENTER);
        painelEsquerdo.add(painelBotoesLista, BorderLayout.SOUTH);

        JPanel painelPlayer = new JPanel(new BorderLayout());
        painelPlayer.add(mediaPlayerComponent, BorderLayout.CENTER);
        painelPlayer.add(criarPainelControles(), BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, painelEsquerdo, painelPlayer);
        splitPane.setDividerLocation(280);
        add(splitPane, BorderLayout.CENTER);

        mediaPlayerComponent.mediaPlayer().events().addMediaPlayerEventListener(new MediaPlayerEventAdapter() {
            @Override
            public void timeChanged(MediaPlayer mediaPlayer, long newTime) {
                atualizarProgresso(mediaPlayer);
            }

            @Override
            public void finished(MediaPlayer mediaPlayer) {
                SwingUtilities.invokeLater(() -> btnPlayPause.setText("Reproduzir"));
            }
        });
    }

    private JPanel criarPainelControles() {
        JPanel painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));

        sliderPosicao.addChangeListener(e -> {
            if (sliderPosicao.getValueIsAdjusting()) {
                long duracao = mediaPlayerComponent.mediaPlayer().status().length();
                if (duracao > 0) {
                    long novoTempo = duracao * sliderPosicao.getValue() / 1000;
                    mediaPlayerComponent.mediaPlayer().controls().setTime(novoTempo);
                }
            }
        });

        JPanel painelSlider = new JPanel(new BorderLayout());
        painelSlider.add(sliderPosicao, BorderLayout.CENTER);
        painelSlider.add(labelTempo, BorderLayout.EAST);

        JButton btnRetroceder = new JButton("<< 10s");
        btnRetroceder.addActionListener(e -> mediaPlayerComponent.mediaPlayer().controls().skipTime(-10000));

        JButton btnAvancar = new JButton("10s >>");
        btnAvancar.addActionListener(e -> mediaPlayerComponent.mediaPlayer().controls().skipTime(10000));

        btnPlayPause.addActionListener(e -> {
            MediaPlayer mp = mediaPlayerComponent.mediaPlayer();
            if (mp.status().isPlaying()) {
                mp.controls().pause();
                btnPlayPause.setText("Reproduzir");
            } else {
                mp.controls().play();
                btnPlayPause.setText("Pausar");
            }
        });

        comboVelocidade.setSelectedItem(1.0);
        comboVelocidade.addActionListener(e -> {
            double velocidade = (Double) comboVelocidade.getSelectedItem();
            mediaPlayerComponent.mediaPlayer().controls().setRate((float) velocidade);
        });

        JButton btnScreenshot = new JButton("Captura de tela");
        btnScreenshot.addActionListener(e -> capturarTela());

        JPanel painelBotoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        painelBotoes.add(btnRetroceder);
        painelBotoes.add(btnPlayPause);
        painelBotoes.add(btnAvancar);
        painelBotoes.add(new JLabel("Velocidade:"));
        painelBotoes.add(comboVelocidade);
        painelBotoes.add(btnScreenshot);

        painel.add(painelSlider);
        painel.add(painelBotoes);
        return painel;
    }

    private void carregarVideos() {
        listModel.clear();
        File dir = new File(diretorioVideos);
        File[] arquivos = dir.listFiles((d, nome) -> nome.toLowerCase().endsWith(".mp4"));
        if (arquivos != null) {
            Arrays.sort(arquivos, Comparator.comparingLong(File::lastModified).reversed());
            for (File f : arquivos) {
                listModel.addElement(f);
            }
        }
        if (listModel.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nenhum vídeo encontrado em:\n" + diretorioVideos, "Vídeos Salvos", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void reproduzirSelecionado() {
        File selecionado = listaVideos.getSelectedValue();
        if (selecionado == null) {
            JOptionPane.showMessageDialog(this, "Selecione um vídeo na lista.", "Nenhum vídeo selecionado", JOptionPane.WARNING_MESSAGE);
            return;
        }
        videoAtual = selecionado;
        setTitle("Vídeos Salvos - " + selecionado.getName());
        mediaPlayerComponent.mediaPlayer().media().play(selecionado.getAbsolutePath());
        btnPlayPause.setText("Pausar");
    }

    private void atualizarProgresso(MediaPlayer mediaPlayer) {
        if (sliderPosicao.getValueIsAdjusting()) {
            return;
        }
        long tempoAtual = mediaPlayer.status().time();
        long duracao = mediaPlayer.status().length();
        SwingUtilities.invokeLater(() -> {
            if (duracao > 0) {
                sliderPosicao.setValue((int) (tempoAtual * 1000 / duracao));
            }
            labelTempo.setText(formatarTempo(tempoAtual) + " / " + formatarTempo(duracao));
        });
    }

    private String formatarTempo(long millis) {
        if (millis < 0) {
            millis = 0;
        }
        long totalSegundos = millis / 1000;
        long horas = totalSegundos / 3600;
        long minutos = (totalSegundos % 3600) / 60;
        long segundos = totalSegundos % 60;
        if (horas > 0) {
            return String.format("%02d:%02d:%02d", horas, minutos, segundos);
        }
        return String.format("%02d:%02d", minutos, segundos);
    }

    private void capturarTela() {
        if (videoAtual == null) {
            JOptionPane.showMessageDialog(this, "Reproduza um vídeo antes de capturar a tela.", "Nenhum vídeo em reprodução", JOptionPane.WARNING_MESSAGE);
            return;
        }
        File pastaScreenshots = new File(diretorioVideos, "screenshots");
        if (!pastaScreenshots.exists()) {
            pastaScreenshots.mkdirs();
        }
        String nomeArquivo = "screenshot_" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date()) + ".png";
        File destino = new File(pastaScreenshots, nomeArquivo);
        boolean ok = mediaPlayerComponent.mediaPlayer().snapshots().save(destino);
        if (ok) {
            JOptionPane.showMessageDialog(this, "Captura salva em:\n" + destino.getAbsolutePath(), "Captura de tela", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "Não foi possível salvar a captura de tela.", "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class VideoCellRenderer extends DefaultListCellRenderer {

        private final SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof File) {
                File f = (File) value;
                setText("<html>" + f.getName() + "<br><small>" + formato.format(new Date(f.lastModified())) + "</small></html>");
            }
            return this;
        }
    }
}
