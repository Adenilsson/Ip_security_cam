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

        // Garante que o processo de gravação seja encerrado ao fechar a aplicação
        Runtime.getRuntime().addShutdownHook(new Thread(JfIpSecurityCam::stopRecording));

        java.awt.EventQueue.invokeLater(() -> {
            JfIpSecurityCam cam = new JfIpSecurityCam();
            criarDiretorioSeNecessario(cam.getDir());
            cam.setVisible(true);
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
