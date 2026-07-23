package ipsecuritycam;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/**
 * Tela de gerenciamento: pasta base onde as câmeras gravam (cada uma em seu
 * próprio subdiretório, nomeado com o nome da câmera) e a lista de câmeras
 * configuradas, com controle de gravação individual ou de todas de uma vez.
 */
public class CameraManagerDialog extends JDialog {

    private static final String[] COLUNAS = {"Nome", "URL", "Porta", "Status"};

    private final JfIpSecurityCam gravador;
    private final JTextField campoDiretorio = new JTextField(20);
    private final DefaultTableModel modeloTabela = new DefaultTableModel(COLUNAS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabelaCameras = new JTable(modeloTabela);
    private List<Camera> cameras = new ArrayList<>();
    private final Timer timerStatus;

    public CameraManagerDialog(Frame owner, JfIpSecurityCam gravador) {
        this(owner, gravador, null);
    }

    /**
     * @param mensagemInicial se não for nula/vazia, é exibida em destaque no topo do
     *                        diálogo (usado quando a aplicação ainda não foi configurada).
     */
    public CameraManagerDialog(Frame owner, JfIpSecurityCam gravador, String mensagemInicial) {
        super(owner, "Gerenciar Câmeras", true);
        this.gravador = gravador;
        initUi(mensagemInicial);
        carregarCameras();
        pack();
        setLocationRelativeTo(owner);

        timerStatus = new Timer(1500, e -> atualizarStatusNaTabela());
        timerStatus.start();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                timerStatus.stop();
            }
        });
    }

    private void initUi(String mensagemInicial) {
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(640, 420));

        getContentPane().setLayout(new BorderLayout(8, 8));

        JPanel painelDiretorio = new JPanel(new BorderLayout(4, 4));
        painelDiretorio.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        painelDiretorio.add(new JLabel("Pasta base dos vídeos:"), BorderLayout.NORTH);
        campoDiretorio.setEditable(false);
        campoDiretorio.setText(gravador.getDir());
        JButton botaoProcurar = new JButton("Procurar...");
        botaoProcurar.addActionListener(e -> escolherDiretorio());
        JPanel painelCampoDir = new JPanel(new BorderLayout(4, 0));
        painelCampoDir.add(campoDiretorio, BorderLayout.CENTER);
        painelCampoDir.add(botaoProcurar, BorderLayout.EAST);
        painelDiretorio.add(painelCampoDir, BorderLayout.CENTER);
        getContentPane().add(painelDiretorio, BorderLayout.NORTH);

        tabelaCameras.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaCameras.setRowHeight(24);
        getContentPane().add(new JScrollPane(tabelaCameras), BorderLayout.CENTER);

        JPanel painelSul = new JPanel(new BorderLayout(4, 4));

        JPanel painelBotoesCameras = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6));
        JButton btnAdicionar = new JButton("Adicionar...");
        btnAdicionar.addActionListener(e -> adicionarCamera());
        JButton btnEditar = new JButton("Editar...");
        btnEditar.addActionListener(e -> editarCameraSelecionada());
        JButton btnRemover = new JButton("Remover");
        btnRemover.addActionListener(e -> removerCameraSelecionada());
        JButton btnIniciar = new JButton("Iniciar");
        btnIniciar.addActionListener(e -> iniciarCameraSelecionada());
        JButton btnParar = new JButton("Parar");
        btnParar.addActionListener(e -> pararCameraSelecionada());
        painelBotoesCameras.add(btnAdicionar);
        painelBotoesCameras.add(btnEditar);
        painelBotoesCameras.add(btnRemover);
        painelBotoesCameras.add(btnIniciar);
        painelBotoesCameras.add(btnParar);

        JPanel painelBotoesGerais = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6));
        JButton btnIniciarTodas = new JButton("Iniciar Todas");
        btnIniciarTodas.addActionListener(e -> iniciarTodas());
        JButton btnPararTodas = new JButton("Parar Todas");
        btnPararTodas.addActionListener(e -> pararTodas());
        JButton btnFechar = new JButton("Fechar");
        btnFechar.addActionListener(e -> dispose());
        painelBotoesGerais.add(btnIniciarTodas);
        painelBotoesGerais.add(btnPararTodas);
        painelBotoesGerais.add(btnFechar);

        painelSul.add(painelBotoesCameras, BorderLayout.NORTH);
        painelSul.add(painelBotoesGerais, BorderLayout.SOUTH);

        if (mensagemInicial != null && !mensagemInicial.trim().isEmpty()) {
            JLabel labelMensagem = new JLabel("<html>" + mensagemInicial + "</html>", SwingConstants.CENTER);
            labelMensagem.setOpaque(true);
            labelMensagem.setBackground(new Color(255, 244, 204));
            labelMensagem.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            painelSul.add(labelMensagem, BorderLayout.CENTER);
        }

        getContentPane().add(painelSul, BorderLayout.SOUTH);
    }

    private void escolherDiretorio() {
        JFileChooser seletor = new JFileChooser(campoDiretorio.getText());
        seletor.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        seletor.setDialogTitle("Selecione a pasta base para salvar os vídeos");
        if (seletor.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            String pasta = seletor.getSelectedFile().getAbsolutePath();
            campoDiretorio.setText(pasta);
            gravador.setDir(pasta);
            File diretorio = new File(pasta);
            if (!diretorio.exists()) {
                diretorio.mkdirs();
            }
            gravador.salvarConfiguracao();
        }
    }

    private void carregarCameras() {
        cameras = gravador.listarCameras();
        atualizarTabela();
    }

    private void atualizarTabela() {
        modeloTabela.setRowCount(0);
        for (Camera c : cameras) {
            modeloTabela.addRow(new Object[]{c.getNome(), c.getUrl(), c.getPorta(), statusTexto(c)});
        }
    }

    private void atualizarStatusNaTabela() {
        for (int i = 0; i < cameras.size() && i < modeloTabela.getRowCount(); i++) {
            modeloTabela.setValueAt(statusTexto(cameras.get(i)), i, 3);
        }
    }

    private String statusTexto(Camera c) {
        return c.isGravando() ? "● Gravando" : "○ Parada";
    }

    private Camera cameraSelecionada() {
        int linha = tabelaCameras.getSelectedRow();
        if (linha < 0 || linha >= cameras.size()) {
            JOptionPane.showMessageDialog(this, "Selecione uma câmera na lista.", "Nenhuma câmera selecionada", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return cameras.get(linha);
    }

    private void adicionarCamera() {
        Camera nova = new Camera(gravador.novoIdCamera());
        CameraEditDialog dialog = new CameraEditDialog(this, nova, cameras);
        dialog.setVisible(true);
        if (dialog.isConfirmado()) {
            gravador.salvarCamera(nova);
            carregarCameras();
        }
    }

    private void editarCameraSelecionada() {
        Camera selecionada = cameraSelecionada();
        if (selecionada == null) {
            return;
        }
        CameraEditDialog dialog = new CameraEditDialog(this, selecionada, cameras);
        dialog.setVisible(true);
        if (dialog.isConfirmado()) {
            gravador.salvarCamera(selecionada);
            carregarCameras();
        }
    }

    private void removerCameraSelecionada() {
        Camera selecionada = cameraSelecionada();
        if (selecionada == null) {
            return;
        }
        int escolha = JOptionPane.showConfirmDialog(this,
                "Remover a câmera \"" + selecionada.getNome() + "\"?\n(Os vídeos já gravados não serão apagados.)",
                "Remover câmera", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (escolha != JOptionPane.YES_OPTION) {
            return;
        }
        selecionada.pararGravacao();
        gravador.removerCamera(selecionada);
        carregarCameras();
    }

    private void iniciarCameraSelecionada() {
        Camera selecionada = cameraSelecionada();
        if (selecionada == null) {
            return;
        }
        selecionada.iniciarGravacao(gravador.getDir(), this::atualizarStatusNaTabela);
        atualizarStatusNaTabela();
    }

    private void pararCameraSelecionada() {
        Camera selecionada = cameraSelecionada();
        if (selecionada == null) {
            return;
        }
        selecionada.pararGravacao();
        atualizarStatusNaTabela();
    }

    private void iniciarTodas() {
        if (cameras.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nenhuma câmera configurada.", "Iniciar Todas", JOptionPane.WARNING_MESSAGE);
            return;
        }
        for (Camera c : cameras) {
            c.iniciarGravacao(gravador.getDir(), this::atualizarStatusNaTabela);
        }
        atualizarStatusNaTabela();
    }

    private void pararTodas() {
        for (Camera c : cameras) {
            c.pararGravacao();
        }
        atualizarStatusNaTabela();
    }
}
