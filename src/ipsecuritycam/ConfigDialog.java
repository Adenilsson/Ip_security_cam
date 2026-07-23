package ipsecuritycam;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * Tela de configurações da câmera (URL, porta, token, tempo de gravação e
 * diretório de destino dos vídeos).
 */
public class ConfigDialog extends JDialog {

    private final JfIpSecurityCam janelaPrincipal;
    private final JTextField campoUrl = new JTextField(20);
    private final JTextField campoPorta = new JTextField(20);
    private final JTextField campoToken = new JTextField(20);
    private final JTextField campoTempo = new JTextField(20);
    private final JTextField campoDiretorio = new JTextField(20);

    public ConfigDialog(Frame owner, JfIpSecurityCam janelaPrincipal) {
        this(owner, janelaPrincipal, null);
    }

    /**
     * @param mensagemInicial se não for nula/vazia, é exibida em destaque no topo do
     *                        diálogo (usado quando a aplicação ainda não foi configurada).
     */
    public ConfigDialog(Frame owner, JfIpSecurityCam janelaPrincipal, String mensagemInicial) {
        super(owner, "Configurações", true);
        this.janelaPrincipal = janelaPrincipal;
        initUi(mensagemInicial);
        preencherValoresAtuais();
        pack();
        setLocationRelativeTo(owner);
    }

    private void initUi(String mensagemInicial) {
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel painelCampos = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        adicionarLinha(painelCampos, c, 0, "URL:", campoUrl);
        adicionarLinha(painelCampos, c, 1, "Porta:", campoPorta);
        adicionarLinha(painelCampos, c, 2, "Token:", campoToken);
        adicionarLinha(painelCampos, c, 3, "Tempo (s):", campoTempo);

        c.gridx = 0;
        c.gridy = 4;
        painelCampos.add(new JLabel("Diretório:"), c);

        campoDiretorio.setEditable(false);
        JPanel painelDiretorio = new JPanel(new BorderLayout(4, 0));
        painelDiretorio.add(campoDiretorio, BorderLayout.CENTER);
        JButton botaoProcurar = new JButton("Procurar...");
        botaoProcurar.addActionListener(e -> escolherDiretorio());
        painelDiretorio.add(botaoProcurar, BorderLayout.EAST);
        c.gridx = 1;
        c.gridy = 4;
        c.weightx = 1;
        painelCampos.add(painelDiretorio, c);

        JButton botaoSalvar = new JButton("Salvar");
        botaoSalvar.addActionListener(e -> salvar());
        JButton botaoCancelar = new JButton("Cancelar");
        botaoCancelar.addActionListener(e -> dispose());

        JPanel painelBotoes = new JPanel();
        painelBotoes.add(botaoSalvar);
        painelBotoes.add(botaoCancelar);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(painelCampos, BorderLayout.CENTER);
        getContentPane().add(painelBotoes, BorderLayout.SOUTH);

        if (mensagemInicial != null && !mensagemInicial.trim().isEmpty()) {
            JLabel labelMensagem = new JLabel("<html>" + mensagemInicial + "</html>", SwingConstants.CENTER);
            labelMensagem.setOpaque(true);
            labelMensagem.setBackground(new Color(255, 244, 204));
            labelMensagem.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            getContentPane().add(labelMensagem, BorderLayout.NORTH);
        }

        setMinimumSize(new Dimension(420, 260));
    }

    private void adicionarLinha(JPanel painel, GridBagConstraints c, int linha, String rotulo, JTextField campo) {
        c.gridx = 0;
        c.gridy = linha;
        c.weightx = 0;
        painel.add(new JLabel(rotulo), c);
        c.gridx = 1;
        c.weightx = 1;
        painel.add(campo, c);
    }

    private void escolherDiretorio() {
        JFileChooser seletor = new JFileChooser(campoDiretorio.getText());
        seletor.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        seletor.setDialogTitle("Selecione o diretório para salvar os vídeos");
        if (seletor.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            campoDiretorio.setText(seletor.getSelectedFile().getAbsolutePath());
        }
    }

    private void preencherValoresAtuais() {
        campoUrl.setText(janelaPrincipal.getUrl());
        campoPorta.setText(janelaPrincipal.getPorta());
        campoToken.setText(janelaPrincipal.getToken());
        campoTempo.setText(String.valueOf(janelaPrincipal.getTempo()));
        campoDiretorio.setText(janelaPrincipal.getDir());
    }

    private void salvar() {
        int tempo;
        try {
            tempo = Integer.parseInt(campoTempo.getText().trim());
            if (tempo <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Informe um tempo de gravação válido (inteiro maior que zero).", "Valor inválido", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (campoDiretorio.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Selecione um diretório para salvar os vídeos.", "Diretório inválido", JOptionPane.ERROR_MESSAGE);
            return;
        }

        janelaPrincipal.setUrl(campoUrl.getText().trim());
        janelaPrincipal.setPorta(campoPorta.getText().trim());
        janelaPrincipal.setToken(campoToken.getText().trim());
        janelaPrincipal.setTempo(tempo);
        janelaPrincipal.setDir(campoDiretorio.getText().trim());

        File diretorio = new File(janelaPrincipal.getDir());
        if (!diretorio.exists()) {
            diretorio.mkdirs();
        }

        janelaPrincipal.salvarConfiguracao();
        janelaPrincipal.sincronizarCamposComEstado();
        dispose();
    }
}
