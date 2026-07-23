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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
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
import javax.swing.Timer;
import uk.co.caprica.vlcj.player.base.MediaPlayer;
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter;
import uk.co.caprica.vlcj.player.component.EmbeddedMediaPlayerComponent;

/**
 * Tela que lista os vídeos gravados em um diretório e permite reproduzi-los
 * com controles de iniciar/pausar, avançar, retroceder, velocidade de
 * exibição e captura de tela.
 */
public class VideoListFrame extends JFrame {

    private static final String TODAS_CAMERAS = "Todas as câmeras";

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
    private boolean emAoVivo;
    private List<Camera> cameras = new ArrayList<>();
    private final Timer timerStatus;
    private JComboBox<String> comboFiltroCamera;

    public VideoListFrame(String diretorioVideos, JfIpSecurityCam gravador) {
        this.diretorioVideos = diretorioVideos;
        this.gravador = gravador;
        this.cameras = gravador.listarCameras();
        setTitle("Vídeos Salvos");
        aplicarIcone();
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
                timerStatus.stop();
                mediaPlayerComponent.mediaPlayer().controls().stop();
                mediaPlayerComponent.release();
                for (Camera c : cameras) {
                    c.pararGravacao();
                }
            }
        });
        // O estado de gravação muda de forma assíncrona (ex: câmera falhando sozinha),
        // então atualiza o indicador periodicamente enquanto a janela está aberta.
        timerStatus = new Timer(2000, e -> atualizarStatusGravacao());
        timerStatus.start();
    }

    private void aplicarIcone() {
        java.net.URL iconUrl = getClass().getResource("/ipsecuritycam/resources/icon.png");
        if (iconUrl != null) {
            setIconImage(new javax.swing.ImageIcon(iconUrl).getImage());
        }
    }

    private JMenuBar criarMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu menuGravacao = new JMenu("Gravação");

        itemIniciarGravacao = new JMenuItem("Iniciar Todas as Gravações");
        itemIniciarGravacao.addActionListener(e -> iniciarGravacao());
        menuGravacao.add(itemIniciarGravacao);

        itemPararGravacao = new JMenuItem("Parar Todas as Gravações");
        itemPararGravacao.addActionListener(e -> pararGravacao());
        menuGravacao.add(itemPararGravacao);

        menuGravacao.addSeparator();

        JMenuItem itemConfiguracoes = new JMenuItem("Gerenciar Câmeras...");
        itemConfiguracoes.addActionListener(e -> abrirGerenciadorCameras());
        menuGravacao.add(itemConfiguracoes);

        menuBar.add(menuGravacao);
        return menuBar;
    }

    private void abrirGerenciadorCameras() {
        CameraManagerDialog dialog = new CameraManagerDialog(this, gravador);
        dialog.setVisible(true);
        // A pasta base e/ou as câmeras podem ter mudado: atualiza tudo.
        diretorioVideos = gravador.getDir();
        cameras = gravador.listarCameras();
        atualizarComboFiltro();
        carregarVideos();
        atualizarStatusGravacao();
    }

    /**
     * Recarrega as opções do filtro de câmera (combo acima da lista de vídeos),
     * mantendo a seleção atual quando ainda existir entre as câmeras configuradas.
     */
    private void atualizarComboFiltro() {
        Object selecionadoAntes = comboFiltroCamera.getSelectedItem();
        comboFiltroCamera.removeAllItems();
        comboFiltroCamera.addItem(TODAS_CAMERAS);
        for (Camera c : cameras) {
            comboFiltroCamera.addItem(c.getNome());
        }
        for (int i = 0; i < comboFiltroCamera.getItemCount(); i++) {
            if (comboFiltroCamera.getItemAt(i).equals(selecionadoAntes)) {
                comboFiltroCamera.setSelectedIndex(i);
                return;
            }
        }
        comboFiltroCamera.setSelectedIndex(0);
    }

    private void iniciarGravacao() {
        if (cameras.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nenhuma câmera configurada. Use \"Gerenciar Câmeras...\" para adicionar uma.", "Iniciar Gravação", JOptionPane.WARNING_MESSAGE);
            return;
        }
        for (Camera c : cameras) {
            c.iniciarGravacao(gravador.getDir(), () -> SwingUtilities.invokeLater(this::atualizarStatusGravacao));
        }
        atualizarStatusGravacao();
    }

    private void pararGravacao() {
        for (Camera c : cameras) {
            c.pararGravacao();
        }
        atualizarStatusGravacao();
    }

    private void atualizarStatusGravacao() {
        long gravando = cameras.stream().filter(Camera::isGravando).count();
        boolean algumaGravando = gravando > 0;
        itemIniciarGravacao.setEnabled(!cameras.isEmpty());
        itemPararGravacao.setEnabled(algumaGravando);
        btnIniciarGravacao.setEnabled(!cameras.isEmpty());
        btnPararGravacao.setEnabled(algumaGravando);
        String texto = cameras.isEmpty()
                ? "○ Nenhuma câmera configurada"
                : (algumaGravando ? "● " + gravando + "/" + cameras.size() + " câmera(s) gravando" : "○ Gravação parada");
        labelStatusGravacao.setText(texto);
        labelStatusGravacao.setForeground(algumaGravando ? new java.awt.Color(200, 0, 0) : java.awt.Color.GRAY);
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

        btnIniciarGravacao = new JButton("Iniciar Todas");
        btnIniciarGravacao.addActionListener(e -> iniciarGravacao());
        btnPararGravacao = new JButton("Parar Todas");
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

        comboFiltroCamera = new JComboBox<>();
        comboFiltroCamera.addActionListener(e -> carregarVideos());
        atualizarComboFiltro();
        JPanel painelFiltro = new JPanel(new BorderLayout(4, 4));
        painelFiltro.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        painelFiltro.add(new JLabel("Câmera:"), BorderLayout.WEST);
        painelFiltro.add(comboFiltroCamera, BorderLayout.CENTER);

        JPanel painelEsquerdo = new JPanel(new BorderLayout());
        painelEsquerdo.add(painelFiltro, BorderLayout.NORTH);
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

        JButton btnAoVivo = new JButton("Ver Ao Vivo");
        btnAoVivo.addActionListener(e -> verAoVivo());

        JPanel painelBotoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        painelBotoes.add(btnRetroceder);
        painelBotoes.add(btnPlayPause);
        painelBotoes.add(btnAvancar);
        painelBotoes.add(new JLabel("Velocidade:"));
        painelBotoes.add(comboVelocidade);
        painelBotoes.add(btnScreenshot);
        painelBotoes.add(btnAoVivo);

        painel.add(painelSlider);
        painel.add(painelBotoes);
        return painel;
    }

    /**
     * Varre a pasta base em busca de vídeos: tanto arquivos soltos nela (gravações
     * antigas, de antes de existir subpasta por câmera) quanto os que estão dentro
     * de cada subpasta de câmera (um nível de profundidade).
     */
    private void carregarVideos() {
        listModel.clear();
        File base = new File(diretorioVideos);
        List<File> todos = new ArrayList<>();

        String filtro = comboFiltroCamera != null ? (String) comboFiltroCamera.getSelectedItem() : TODAS_CAMERAS;
        boolean todasAsCameras = filtro == null || TODAS_CAMERAS.equals(filtro);
        Camera cameraFiltrada = todasAsCameras ? null
                : cameras.stream().filter(c -> c.getNome().equals(filtro)).findFirst().orElse(null);

        File[] itensBase = base.listFiles();
        if (itensBase != null) {
            for (File item : itensBase) {
                if (item.isDirectory()) {
                    // Com filtro ativo, só entra na subpasta da câmera escolhida.
                    if (cameraFiltrada != null && !item.getName().equalsIgnoreCase(cameraFiltrada.nomePasta())) {
                        continue;
                    }
                    File[] videosDaCamera = item.listFiles((d, nome) -> nome.toLowerCase().endsWith(".mp4"));
                    if (videosDaCamera != null) {
                        todos.addAll(Arrays.asList(videosDaCamera));
                    }
                } else if (todasAsCameras && item.getName().toLowerCase().endsWith(".mp4")) {
                    // Arquivos soltos na pasta base (gravações antigas, sem câmera) só aparecem sem filtro.
                    todos.add(item);
                }
            }
        }
        todos.sort(Comparator.comparingLong(File::lastModified).reversed());
        for (File f : todos) {
            listModel.addElement(f);
        }
        if (listModel.isEmpty()) {
            String descricao = todasAsCameras ? diretorioVideos : (diretorioVideos + " (câmera: " + filtro + ")");
            JOptionPane.showMessageDialog(this, "Nenhum vídeo encontrado em:\n" + descricao, "Vídeos Salvos", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void reproduzirSelecionado() {
        File selecionado = listaVideos.getSelectedValue();
        if (selecionado == null) {
            JOptionPane.showMessageDialog(this, "Selecione um vídeo na lista.", "Nenhum vídeo selecionado", JOptionPane.WARNING_MESSAGE);
            return;
        }
        emAoVivo = false;
        videoAtual = selecionado;
        setTitle("Vídeos Salvos - " + selecionado.getName());
        mediaPlayerComponent.mediaPlayer().media().play(selecionado.getAbsolutePath());
        btnPlayPause.setText("Pausar");
    }

    /**
     * Abre o stream ao vivo da câmera no player, sem afetar a gravação em andamento
     * (o ffmpeg da gravação e o player usam conexões HTTP independentes com a câmera).
     */
    private void verAoVivo() {
        if (cameras.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nenhuma câmera configurada. Use \"Gerenciar Câmeras...\" para adicionar uma.", "Ver Ao Vivo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Camera escolhida;
        if (cameras.size() == 1) {
            escolhida = cameras.get(0);
        } else {
            String[] nomes = cameras.stream().map(Camera::getNome).toArray(String[]::new);
            String nomeEscolhido = (String) JOptionPane.showInputDialog(this, "Escolha a câmera:", "Ver Ao Vivo",
                    JOptionPane.QUESTION_MESSAGE, null, nomes, nomes[0]);
            if (nomeEscolhido == null) {
                return;
            }
            escolhida = cameras.stream().filter(c -> c.getNome().equals(nomeEscolhido)).findFirst().orElse(null);
            if (escolhida == null) {
                return;
            }
        }
        emAoVivo = true;
        videoAtual = null;
        setTitle("Vídeos Salvos - Ao vivo (" + escolhida.getNome() + ")");
        mediaPlayerComponent.mediaPlayer().media().play(escolhida.obterUrlAoVivo());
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
        if (videoAtual == null && !emAoVivo) {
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

    /**
     * Classe interna (não estática) para poder ler {@code diretorioVideos} atualizado
     * a cada renderização e assim identificar corretamente a subpasta/câmera de cada vídeo.
     */
    private class VideoCellRenderer extends DefaultListCellRenderer {

        private final SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof File) {
                File f = (File) value;
                File pastaPai = f.getParentFile();
                String nomePastaBase = new File(diretorioVideos).getName();
                String camera = (pastaPai != null && !pastaPai.getName().equalsIgnoreCase(nomePastaBase)) ? pastaPai.getName() : null;
                String prefixoCamera = camera != null ? ("<b>" + camera + "</b> — ") : "";
                setText("<html>" + prefixoCamera + f.getName() + "<br><small>" + formato.format(new Date(f.lastModified())) + "</small></html>");
            }
            return this;
        }
    }
}
