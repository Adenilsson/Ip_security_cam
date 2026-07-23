/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Main.java to edit this template
 */
package ipsecuritycam;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 *
 * @author noslineda
 */
public class IpSecurityCam {

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        /* Set the Nimbus look and feel, if disponível */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException | InstantiationException | IllegalAccessException
                | javax.swing.UnsupportedLookAndFeelException ex) {
            Logger.getLogger(IpSecurityCam.class.getName()).log(Level.SEVERE, null, ex);
        }

        java.awt.EventQueue.invokeLater(() -> {
            // JfIpSecurityCam deixou de ser a tela inicial: agora só guarda a pasta
            // base e a lista de câmeras configuradas, usadas pelo menu da tela de vídeos.
            // Encerrar as gravações em andamento é responsabilidade do fechamento da
            // VideoListFrame (windowClosing), que conhece a lista de câmeras ativas.
            JfIpSecurityCam gravador = new JfIpSecurityCam();
            gravador.carregarConfiguracaoSalva();

            if (!gravador.isConfigurado()) {
                CameraManagerDialog dialogInicial = new CameraManagerDialog(null, gravador,
                        "Nenhuma pasta de vídeos configurada. Configure a pasta base e adicione ao menos uma câmera para continuar.");
                dialogInicial.setVisible(true);

                if (!gravador.isConfigurado()) {
                    javax.swing.JOptionPane.showMessageDialog(null,
                            "É necessário configurar a pasta de vídeos para usar o aplicativo.",
                            "Configuração necessária", javax.swing.JOptionPane.WARNING_MESSAGE);
                    // Sem essa chamada a JVM ficaria viva "pendurada": a thread do AWT
                    // segue rodando mesmo sem nenhuma janela aberta.
                    System.exit(0);
                    return;
                }
            }

            criarDiretorioSeNecessario(gravador.getDir());

            VideoListFrame telaPrincipal = new VideoListFrame(gravador.getDir(), gravador);
            telaPrincipal.setVisible(true);
        });
    }

    private static void criarDiretorioSeNecessario(String dirPath) {
        File diretorio = new File(dirPath);
        if (!diretorio.exists()) {
            boolean criado = diretorio.mkdirs();
            if (criado) {
                System.out.println("Diretório criado com sucesso: " + dirPath);
            } else {
                System.out.println("Erro ao criar o diretório.");
            }
        } else {
            System.out.println("O diretório já existe: " + dirPath);
        }
    }

}
