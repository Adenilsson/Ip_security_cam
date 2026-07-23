/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package ipsecuritycam;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 *
 * @author noslineda
 */
public class JfIpSecurityCam extends javax.swing.JFrame {
    private volatile boolean gravando = false; // Controla se a gravação contínua está ativa
    private String porta="";
    private String token="";
    private int tempo=60;
    // Vazio até o usuário configurar (ou até ser carregado de uma execução anterior).
    // isConfigurado() usa isso para decidir se a tela de Configurações deve aparecer no início.
    private String dir="";
    private static Process process; // Variável para armazenar o processo
    private Thread recordingThread; // Thread da gravação contínua em andamento
    public String url = "192.168.15.4";

    private static final String PREF_DIR = "dir";
    private static final String NODE_CAMERAS = "cameras";

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(JfIpSecurityCam.class);
    }

    /**
     * @return true se já existe uma pasta base de vídeos configurada.
     */
    public boolean isConfigurado() {
        return dir != null && !dir.trim().isEmpty();
    }

    /**
     * Carrega a pasta base salva de uma execução anterior, se existir.
     * Se nunca foi configurado, o estado permanece com {@link #isConfigurado()} retornando false.
     */
    public void carregarConfiguracaoSalva() {
        String dirSalvo = prefs().get(PREF_DIR, "");
        if (dirSalvo == null || dirSalvo.trim().isEmpty()) {
            return;
        }
        this.dir = dirSalvo;
        migrarCameraUnicaSeNecessario();
    }

    /**
     * Versões anteriores desta aplicação suportavam apenas uma câmera, com URL/porta/
     * token/tempo salvos direto nesta classe. Se ainda existir essa configuração antiga
     * e nenhuma câmera já tiver sido migrada, cria uma câmera "Câmera 1" com esses dados
     * para que o usuário não perca a configuração feita antes do suporte a múltiplas câmeras.
     */
    private void migrarCameraUnicaSeNecessario() {
        Preferences p = prefs();
        try {
            if (p.node(NODE_CAMERAS).childrenNames().length > 0) {
                return;
            }
        } catch (BackingStoreException e) {
            return;
        }
        String urlAntiga = p.get("url", "");
        if (urlAntiga.trim().isEmpty()) {
            return;
        }
        Camera migrada = new Camera(novoIdCamera());
        migrada.setNome("Câmera 1");
        migrada.setUrl(urlAntiga);
        migrada.setPorta(p.get("porta", ""));
        migrada.setToken(p.get("token", ""));
        migrada.setTempo(p.getInt("tempo", 60));
        salvarCamera(migrada);
        System.out.println("Configuração de câmera única migrada para \"Câmera 1\".");
    }

    /**
     * Persiste a pasta base atual para ser reaproveitada na próxima execução.
     */
    public void salvarConfiguracao() {
        prefs().put(PREF_DIR, dir == null ? "" : dir);
    }

    // Cache em memória: única fonte de verdade das câmeras durante a execução. Sem isso,
    // cada tela (VideoListFrame, CameraManagerDialog) que chamasse listarCameras() receberia
    // objetos Camera diferentes para a "mesma" câmera - e o estado de gravação (thread/processo,
    // que vive dentro do objeto Camera) de uma tela ficaria invisível para a outra, fazendo os
    // botões de iniciar/parar parecerem não fazer nada.
    private List<Camera> cameras;

    /**
     * @return a lista de câmeras configuradas - sempre a mesma lista e as mesmas instâncias
     * de {@link Camera} durante toda a execução, carregada da configuração salva na primeira
     * chamada. Iniciar/parar a gravação de uma câmera aqui é visto por qualquer tela que use
     * esta mesma lista.
     */
    public List<Camera> listarCameras() {
        if (cameras == null) {
            cameras = carregarCamerasSalvas();
        }
        return cameras;
    }

    private List<Camera> carregarCamerasSalvas() {
        List<Camera> lista = new ArrayList<>();
        try {
            Preferences camerasNode = prefs().node(NODE_CAMERAS);
            for (String id : camerasNode.childrenNames()) {
                Preferences n = camerasNode.node(id);
                Camera c = new Camera(id);
                c.setNome(n.get("nome", ""));
                c.setUrl(n.get("url", ""));
                c.setPorta(n.get("porta", ""));
                c.setToken(n.get("token", ""));
                c.setTempo(n.getInt("tempo", 60));
                lista.add(c);
            }
        } catch (BackingStoreException e) {
            System.out.println("Erro ao carregar câmeras: " + e.getMessage());
        }
        lista.sort(Comparator.comparing(Camera::getNome, String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    /**
     * @return um id novo, ainda não usado, para uma câmera nova.
     */
    public String novoIdCamera() {
        return UUID.randomUUID().toString();
    }

    /**
     * Persiste os dados de uma câmera (nova ou existente, identificada por {@link Camera#getId()})
     * e garante que ela esteja na lista em memória usada por todas as telas.
     */
    public void salvarCamera(Camera c) {
        Preferences n = prefs().node(NODE_CAMERAS).node(c.getId());
        n.put("nome", c.getNome() == null ? "" : c.getNome());
        n.put("url", c.getUrl() == null ? "" : c.getUrl());
        n.put("porta", c.getPorta() == null ? "" : c.getPorta());
        n.put("token", c.getToken() == null ? "" : c.getToken());
        n.putInt("tempo", c.getTempo());

        List<Camera> lista = listarCameras();
        if (!lista.contains(c)) {
            lista.add(c);
        }
        lista.sort(Comparator.comparing(Camera::getNome, String.CASE_INSENSITIVE_ORDER));
    }

    /**
     * Remove a configuração salva de uma câmera (e da lista em memória). Não afeta os vídeos já gravados.
     */
    public void removerCamera(Camera c) {
        try {
            prefs().node(NODE_CAMERAS).node(c.getId()).removeNode();
        } catch (BackingStoreException e) {
            System.out.println("Erro ao remover câmera: " + e.getMessage());
        }
        listarCameras().remove(c);
    }

    // Mantido apenas para o formulário legado (nunca exibido) ainda compilar;
    // a URL de gravação de cada câmera agora é construída em Camera.java.
    private static String buildVideoUrl(String url, String porta, String token) {
        String portaEfetiva = (porta == null || porta.trim().isEmpty()) ? "8080" : porta.trim();
        String base = "http://" + url + ":" + portaEfetiva + "/video";
        if (token == null || token.trim().isEmpty()) {
            return base;
        }
        return base + "?token=" + token.trim();
    }

    private static List<String> buildFfmpegCommand(String videoUrl, int duration, String outputFilePath) {
        List<String> command = new ArrayList<>();
        command.add("ffmpeg");
        // "-t" antes do "-i" limita o tempo de LEITURA do stream de entrada.
        // Streams de câmeras IP (MJPEG/HTTP) geralmente não têm timestamps confiáveis,
        // então "-t" como opção de saída (depois do "-i") é ignorado e a gravação
        // nunca corta no tempo configurado.
        command.add("-t");
        command.add(String.valueOf(duration));
        command.add("-i");
        command.add(videoUrl);
        command.add("-c");
        command.add("copy");
        command.add(outputFilePath);
        return command;
    }

    public void startContinuousRecording(int duracao, String dir, String url) {
        while (gravando) { // Apenas grava se 'gravando' for true
            LocalDateTime now = LocalDateTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
            String formattedDateTime = now.format(formatter);

            String videoUrl = buildVideoUrl(url, getPorta(), getToken());
            System.out.println(videoUrl);
            String outputFilePath = dir + File.separator + "video_" + formattedDateTime + ".mp4";
            List<String> command = buildFfmpegCommand(videoUrl, duracao, outputFilePath);

            try {
                executeCommand(command, formattedDateTime);
                System.out.println("Gravação concluída! Verificando se deve continuar...");
            } catch (IOException e) {
                System.out.println("Erro ao gravar o vídeo: " + e.getMessage());
            }

            if (!gravando) {
                break;
            }
        // Aguarda antes de iniciar a nova gravação
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Gravação interrompida.");
                break;
            }
        }
    }
    public static boolean executeCommand(List<String> command, String timer) throws IOException {
        process = new ProcessBuilder(command).start(); // Armazenar o processo
        System.out.println("Inicio da Gravação: " + timer);
        Thread outputThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println(line);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        Thread errorThread = new Thread(() -> {
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = errorReader.readLine()) != null) {
                    System.err.println(line);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        outputThread.start();
        errorThread.start();
        try {
            process.waitFor();
            outputThread.join();
            errorThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Processo foi interrompido", e);
        } finally {
            if (process.isAlive()) {
                process.destroy(); 
            }
        }
        return true;
    }
    
    // Método para finalizar a gravação
    public static void stopRecording() {

        if (process != null) {
            process.destroy();
            System.out.println("Gravação finalizada.");
        }
    }

    /**
     * Creates new form JfIpSecurityCam
     */
    public JfIpSecurityCam() {
        initComponents();
        btn_para.setEnabled(false);
    }

    /**
     * Atualiza os campos exibidos na tela principal após uma alteração feita
     * pela tela de Configurações.
     */
    void sincronizarCamposComEstado() {
        input_url.setText(getUrl());
        input_porta.setText(getPorta());
        input_token.setText(getToken());
        input_tempo.setText(String.valueOf(getTempo()));
        diretorio.setText(getDir());
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jFileChooser1 = new javax.swing.JFileChooser();
        jFileChooser2 = new javax.swing.JFileChooser();
        jFileChooser3 = new javax.swing.JFileChooser();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        input_url = new javax.swing.JTextField();
        jLabel3 = new javax.swing.JLabel();
        input_porta = new javax.swing.JTextField();
        jLabel4 = new javax.swing.JLabel();
        input_tempo = new javax.swing.JTextField();
        jLabel5 = new javax.swing.JLabel();
        input_token = new javax.swing.JTextField();
        btn_gravar = new javax.swing.JButton();
        btn_para = new javax.swing.JButton();
        jButton1 = new javax.swing.JButton();
        diretorio = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        jLabel1.setFont(new java.awt.Font("SansSerif", 1, 36)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(51, 51, 255));
        jLabel1.setText("IP Security Camera");

        jLabel2.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        jLabel2.setText("URL:");

        input_url.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        input_url.setText("192.168.15.78");
        input_url.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                input_urlActionPerformed(evt);
            }
        });

        jLabel3.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        jLabel3.setText("Porta");

        input_porta.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        input_porta.setText("8080");
        input_porta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                input_portaActionPerformed(evt);
            }
        });

        jLabel4.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        jLabel4.setText("Tempo:");

        input_tempo.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        input_tempo.setText("60");
        input_tempo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                input_tempoActionPerformed(evt);
            }
        });

        jLabel5.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        jLabel5.setText("Token:");

        input_token.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        input_token.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                input_tokenActionPerformed(evt);
            }
        });

        btn_gravar.setBackground(new java.awt.Color(0, 204, 51));
        btn_gravar.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        btn_gravar.setText("Iniciar Gravação");
        btn_gravar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_gravarActionPerformed(evt);
            }
        });

        btn_para.setBackground(new java.awt.Color(255, 0, 0));
        btn_para.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        btn_para.setText("Parar Gravação");
        btn_para.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_paraActionPerformed(evt);
            }
        });

        jButton1.setBackground(new java.awt.Color(153, 153, 255));
        jButton1.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        jButton1.setText("Salvar video em:");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        diretorio.setBackground(new java.awt.Color(255, 255, 255));
        diretorio.setFont(new java.awt.Font("SansSerif", 0, 24)); // NOI18N
        diretorio.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent evt) {
                diretorioAncestorAdded(evt);
            }
            public void ancestorMoved(javax.swing.event.AncestorEvent evt) {
            }
            public void ancestorRemoved(javax.swing.event.AncestorEvent evt) {
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(114, 114, 114)
                        .addComponent(jLabel2)
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(btn_gravar, javax.swing.GroupLayout.PREFERRED_SIZE, 294, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btn_para, javax.swing.GroupLayout.PREFERRED_SIZE, 295, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                                .addComponent(input_url, javax.swing.GroupLayout.PREFERRED_SIZE, 275, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(32, 32, 32)
                                .addComponent(jLabel3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(input_porta, javax.swing.GroupLayout.PREFERRED_SIZE, 119, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(30, 30, 30)
                                .addComponent(jLabel4)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(input_tempo, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(30, 30, 30)
                                .addComponent(jLabel5)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(input_token, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 180, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(diretorio, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(318, 318, 318)
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 338, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(124, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(29, 29, 29)
                .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 82, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(36, 36, 36)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2)
                    .addComponent(input_url, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel3)
                    .addComponent(input_porta, javax.swing.GroupLayout.PREFERRED_SIZE, 59, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel4)
                    .addComponent(input_tempo, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel5)
                    .addComponent(input_token, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(45, 45, 45)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(diretorio, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(105, 105, 105)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btn_para, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_gravar, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(85, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void input_urlActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_input_urlActionPerformed
        // TODO add your handling code here:
        setUrl(input_url.getText());
        System.out.println(getUrl());
    }//GEN-LAST:event_input_urlActionPerformed

    private void input_portaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_input_portaActionPerformed
        // TODO add your handling code here:
        setPorta(input_porta.getText());
        System.out.println(getPorta());
    }//GEN-LAST:event_input_portaActionPerformed

    private void input_tokenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_input_tokenActionPerformed
        // TODO add your handling code here:
        setToken(input_token.getText());
        System.out.println(getToken());
    }//GEN-LAST:event_input_tokenActionPerformed

    private void input_tempoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_input_tempoActionPerformed
        // TODO add your handling code here:
        String valor = input_tempo.getText();
        try {
            setTempo(Integer.parseInt(valor.trim()));
            System.out.println(getTempo());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Tempo inválido. Informe um número inteiro de segundos.", "Valor inválido", JOptionPane.ERROR_MESSAGE);
            input_tempo.setText(String.valueOf(getTempo()));
        }
    }//GEN-LAST:event_input_tempoActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        // TODO add your handling code here:
        SwingUtilities.invokeLater(() -> {
            JFileChooser seletor = new JFileChooser();
            seletor.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            seletor.setDialogTitle("Selecione o diretório para salvar os vídeos");

            int escolha = seletor.showOpenDialog(null);
            if (escolha == JFileChooser.APPROVE_OPTION) {
                File diretorioSelecionado = seletor.getSelectedFile();
                setDir(diretorioSelecionado.getAbsolutePath());
                diretorio.setText(dir);
                System.out.println("Diretório escolhido: " + diretorioSelecionado.getAbsolutePath());
                System.out.println("Dir: "+ getDir());
            } else {
                System.out.println("Nenhum diretório selecionado.");
            }
        });
       
    }//GEN-LAST:event_jButton1ActionPerformed

    private void diretorioAncestorAdded(javax.swing.event.AncestorEvent evt) {//GEN-FIRST:event_diretorioAncestorAdded
        // TODO add your handling code here:
        diretorio.setText(dir);
    }//GEN-LAST:event_diretorioAncestorAdded
    
    private void btn_gravarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_gravarActionPerformed
        if (recordingThread != null && recordingThread.isAlive()) {
            System.out.println("Gravação já está em andamento.");
            return;
        }
        setUrl(input_url.getText());
        setPorta(input_porta.getText());
        setToken(input_token.getText());
        try {
            setTempo(Integer.parseInt(input_tempo.getText().trim()));
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Tempo inválido. Informe um número inteiro de segundos.", "Valor inválido", JOptionPane.ERROR_MESSAGE);
            input_tempo.setText(String.valueOf(getTempo()));
            return;
        }
        gravando = true; // Retoma a gravação contínua
        btn_gravar.setEnabled(false);
        btn_para.setEnabled(true);
        recordingThread = new Thread(() -> {
            startContinuousRecording(getTempo(), getDir(), url);
            SwingUtilities.invokeLater(() -> {
                btn_gravar.setEnabled(true);
                btn_para.setEnabled(false);
            });
        });
        recordingThread.start(); // Inicia a gravação em uma thread separada
    }//GEN-LAST:event_btn_gravarActionPerformed

    private void btn_paraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_paraActionPerformed
        gravando = false; // Interrompe a gravação contínua
        stopRecording(); // Encerra imediatamente o processo do FFmpeg em andamento
        System.out.println("Gravação parada.");

    }//GEN-LAST:event_btn_paraActionPerformed

    public String getDir() {
        return this.dir;
    }

    public void setDir(String dir) {
        this.dir = dir;
    }
    
    public String getUrl() {
        return this.url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getPorta() {
        return this.porta;
    }

    public void setPorta(String porta) {
        this.porta = porta;
    }

    public String getToken() {
        return this.token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public int getTempo() {
        return this.tempo;
    }

    public void setTempo(int tempo) {
        this.tempo = tempo;
    }

    
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btn_gravar;
    private javax.swing.JButton btn_para;
    private javax.swing.JLabel diretorio;
    private javax.swing.JTextField input_porta;
    private javax.swing.JTextField input_tempo;
    private javax.swing.JTextField input_token;
    private javax.swing.JTextField input_url;
    private javax.swing.JButton jButton1;
    private javax.swing.JFileChooser jFileChooser1;
    private javax.swing.JFileChooser jFileChooser2;
    private javax.swing.JFileChooser jFileChooser3;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    // End of variables declaration//GEN-END:variables
}
