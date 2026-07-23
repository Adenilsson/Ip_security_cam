package ipsecuritycam;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Uma câmera configurada: dados de conexão e o controle da sua própria
 * gravação contínua em background, independente das demais câmeras (cada
 * instância tem seu próprio processo do ffmpeg e sua própria thread - ao
 * contrário do antigo esquema de único {@code Process} estático, que não
 * suportaria gravar mais de uma câmera ao mesmo tempo).
 */
public class Camera {

    // No instalador, o ffmpeg.exe fica empacotado junto do app (pasta "ffmpeg/bin"
    // ao lado do .jar); em execução a partir do código-fonte (sem instalador), cai
    // para "ffmpeg" simples, dependendo do PATH do sistema como antes.
    private static final String CAMINHO_FFMPEG = resolverCaminhoFfmpeg();

    private static String resolverCaminhoFfmpeg() {
        try {
            File jarOuClasses = new File(Camera.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dirDoApp = jarOuClasses.isFile() ? jarOuClasses.getParentFile() : jarOuClasses;
            File ffmpegEmpacotado = new File(dirDoApp, "ffmpeg" + File.separator + "bin" + File.separator + "ffmpeg.exe");
            if (ffmpegEmpacotado.isFile()) {
                return ffmpegEmpacotado.getAbsolutePath();
            }
        } catch (Exception ignored) {
            // segue para o fallback abaixo
        }
        return "ffmpeg";
    }

    private final String id;
    private String nome = "";
    private String url = "";
    private String porta = "";
    private String token = "";
    private int tempo = 60;

    private volatile boolean gravando = false;
    private volatile Process process;
    private Thread recordingThread;

    public Camera(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getPorta() {
        return porta;
    }

    public void setPorta(String porta) {
        this.porta = porta;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public int getTempo() {
        return tempo;
    }

    public void setTempo(int tempo) {
        this.tempo = tempo;
    }

    /**
     * Nome sanitizado para uso como nome de subdiretório (remove caracteres
     * inválidos em nomes de pasta no Windows/Linux).
     */
    public String nomePasta() {
        String limpo = nome == null ? "" : nome.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        return limpo.isEmpty() ? "camera_" + id.substring(0, Math.min(8, id.length())) : limpo;
    }

    /**
     * Subpasta desta câmera dentro da pasta base configurada.
     */
    public File pastaDestino(String pastaBase) {
        return new File(pastaBase, nomePasta());
    }

    private String buildVideoUrl() {
        return buildUrl("/video");
    }

    /**
     * URL do stream de áudio (AAC/ADTS bruto) desta câmera, servido separadamente
     * do vídeo (endpoint "/audio").
     */
    private String buildAudioUrl() {
        return buildUrl("/audio");
    }

    private String buildUrl(String caminho) {
        String portaEfetiva = (porta == null || porta.trim().isEmpty()) ? "8080" : porta.trim();
        String base = "http://" + url + ":" + portaEfetiva + caminho;
        if (token == null || token.trim().isEmpty()) {
            return base;
        }
        return base + "?token=" + token.trim();
    }

    /**
     * URL do stream ao vivo desta câmera (mesma URL usada para gravar). A câmera
     * aceita múltiplas conexões simultâneas no endpoint de vídeo, então abrir isso
     * no player não interfere na gravação em andamento.
     */
    public String obterUrlAoVivo() {
        return buildVideoUrl();
    }

    public boolean isGravando() {
        return recordingThread != null && recordingThread.isAlive();
    }

    /**
     * Inicia a gravação contínua desta câmera em uma thread própria. Não faz nada
     * se essa câmera já estiver gravando.
     */
    public void iniciarGravacao(String pastaBase, Runnable aoFinalizar) {
        if (isGravando()) {
            return;
        }
        File pastaCamera = pastaDestino(pastaBase);
        if (!pastaCamera.exists()) {
            pastaCamera.mkdirs();
        }
        gravando = true;
        recordingThread = new Thread(() -> {
            gravarContinuamente(pastaCamera.getAbsolutePath());
            if (aoFinalizar != null) {
                aoFinalizar.run();
            }
        }, "gravacao-" + nomePasta());
        recordingThread.start();
    }

    /**
     * Interrompe a gravação contínua desta câmera e encerra imediatamente o
     * processo do ffmpeg em andamento (se houver).
     */
    public void pararGravacao() {
        gravando = false;
        if (process != null) {
            process.destroy();
        }
    }

    private void gravarContinuamente(String pastaDestino) {
        while (gravando) {
            LocalDateTime now = LocalDateTime.now();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
            String formattedDateTime = now.format(formatter);

            String videoUrl = buildVideoUrl();
            String audioUrl = buildAudioUrl();
            String outputFilePath = pastaDestino + File.separator + "video_" + formattedDateTime + ".mp4";
            List<String> command = buildFfmpegCommand(videoUrl, audioUrl, tempo, outputFilePath);

            try {
                executarComando(command);
                System.out.println("[" + nome + "] Gravação concluída! Verificando se deve continuar...");
            } catch (IOException e) {
                System.out.println("[" + nome + "] Erro ao gravar o vídeo: " + e.getMessage());
            }

            if (!gravando) {
                break;
            }
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[" + nome + "] Gravação interrompida.");
                break;
            }
        }
    }

    private static List<String> buildFfmpegCommand(String videoUrl, String audioUrl, int duration, String outputFilePath) {
        List<String> command = new ArrayList<>();
        command.add(CAMINHO_FFMPEG);
        // "-t" antes do "-i" limita o tempo de LEITURA de cada stream de entrada.
        // Streams de câmeras IP (MJPEG/HTTP) geralmente não têm timestamps confiáveis,
        // então "-t" como opção de saída (depois do último "-i") é ignorado e a gravação
        // nunca corta no tempo configurado.
        command.add("-t");
        command.add(String.valueOf(duration));
        command.add("-i");
        command.add(videoUrl);
        // Áudio vem de um endpoint HTTP separado (stream bruto AAC/ADTS): "-f aac"
        // evita depender da autodetecção de formato do ffmpeg nesse stream ao vivo.
        command.add("-f");
        command.add("aac");
        command.add("-t");
        command.add(String.valueOf(duration));
        command.add("-i");
        command.add(audioUrl);
        command.add("-map");
        command.add("0:v:0");
        command.add("-map");
        command.add("1:a:0");
        command.add("-c:v");
        command.add("copy");
        command.add("-c:a");
        command.add("copy");
        // Encerra quando o mais curto dos dois streams terminar, evitando que a
        // gravação fique "pendurada" se um dos dois falhar antes do outro.
        command.add("-shortest");
        command.add(outputFilePath);
        return command;
    }

    private void executarComando(List<String> command) throws IOException {
        process = new ProcessBuilder(command).start();
        System.out.println("[" + nome + "] Início da gravação");
        Thread outputThread = new Thread(() -> descartarSaida(process.getInputStream(), System.out));
        Thread errorThread = new Thread(() -> descartarSaida(process.getErrorStream(), System.err));
        outputThread.setDaemon(true);
        errorThread.setDaemon(true);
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
    }

    private void descartarSaida(InputStream in, java.io.PrintStream destino) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
            String linha;
            while ((linha = reader.readLine()) != null) {
                destino.println("[" + nome + "] " + linha);
            }
        } catch (IOException ignored) {
        }
    }
}
