/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Main.java to edit this template
 */
package ipsecuritycam;

import java.io.File;

/**
 *
 * @author noslineda
 */
public class IpSecurityCam {

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        // TODO code application logic here
        // Cria um objeto File
   
        JfIpSecurityCam cam =  new JfIpSecurityCam();
        cam.setVisible(true);
        File diretorio = new File(cam.getDir());
    // Verifica se o diretório já existe, se não, cria
        if (!diretorio.exists()) {
            boolean criado = diretorio.mkdirs();
            if (criado) {
                System.out.println("Diretório criado com sucesso: " + cam.getDir());
                
                
            } else {
                System.out.println("Erro ao criar o diretório.");
            }
        } else {
            System.out.println("O diretório já existe: " + cam.getDir());
        } 
    }
    
}
