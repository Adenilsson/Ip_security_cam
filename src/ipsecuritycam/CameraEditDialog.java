package ipsecuritycam;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Formulário para adicionar ou editar uma única câmera (nome, URL, porta,
 * token e tempo de cada gravação). O nome é usado como nome do subdiretório
 * onde os vídeos dessa câmera são salvos, por isso precisa ser único.
 */
public class CameraEditDialog extends JDialog {

    private final Camera camera;
    private final List<Camera> outrasCameras;
    private final JTextField campoNome = new JTextField(20);
    private final JTextField campoUrl = new JTextField(20);
    private final JTextField campoPorta = new JTextField(20);
    private final JTextField campoToken = new JTextField(20);
    private final JTextField campoTempo = new JTextField(20);
    private boolean confirmado = false;

    /**
     * @param camera        câmera a editar (seus campos já devem estar preenchidos para edição,
     *                       ou em branco para uma câmera nova).
     * @param outrasCameras as demais câmeras já configuradas, usadas para validar nome duplicado.
     */
    public CameraEditDialog(Window owner, Camera camera, List<Camera> outrasCameras) {
        super(owner, camera.getNome().isEmpty() ? "Nova Câmera" : "Editar Câmera", ModalityType.APPLICATION_MODAL);
        this.camera = camera;
        this.outrasCameras = outrasCameras;
        initUi();
        preencherValoresAtuais();
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * @return true se o usuário salvou (clicou em "Salvar" com dados válidos).
     */
    public boolean isConfirmado() {
        return confirmado;
    }

    private void initUi() {
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel painelCampos = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        adicionarLinha(painelCampos, c, 0, "Nome:", campoNome);
        adicionarLinha(painelCampos, c, 1, "URL:", campoUrl);
        adicionarLinha(painelCampos, c, 2, "Porta:", campoPorta);
        adicionarLinha(painelCampos, c, 3, "Token:", campoToken);
        adicionarLinha(painelCampos, c, 4, "Tempo por arquivo (s):", campoTempo);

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
        setMinimumSize(new Dimension(380, 240));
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

    private void preencherValoresAtuais() {
        campoNome.setText(camera.getNome());
        campoUrl.setText(camera.getUrl());
        campoPorta.setText(camera.getPorta());
        campoToken.setText(camera.getToken());
        campoTempo.setText(String.valueOf(camera.getTempo()));
    }

    private void salvar() {
        String nome = campoNome.getText().trim();
        if (nome.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Informe um nome para a câmera.", "Nome inválido", JOptionPane.ERROR_MESSAGE);
            return;
        }
        for (Camera outra : outrasCameras) {
            if (!outra.getId().equals(camera.getId()) && outra.getNome().equalsIgnoreCase(nome)) {
                JOptionPane.showMessageDialog(this, "Já existe uma câmera com esse nome.\nEscolha um nome diferente.", "Nome duplicado", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }

        String url = campoUrl.getText().trim();
        if (url.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Informe a URL/IP da câmera.", "URL inválida", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int tempo;
        try {
            tempo = Integer.parseInt(campoTempo.getText().trim());
            if (tempo <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Informe um tempo válido (inteiro maior que zero) de segundos por arquivo.", "Valor inválido", JOptionPane.ERROR_MESSAGE);
            return;
        }

        camera.setNome(nome);
        camera.setUrl(url);
        camera.setPorta(campoPorta.getText().trim());
        camera.setToken(campoToken.getText().trim());
        camera.setTempo(tempo);

        confirmado = true;
        dispose();
    }
}
