package serveur;

import serveur.UDP.ServeurUDP;
import serveur.JMS.ServeurJMS;
import serveur.RMI.ServeurRMI;

public class MainServeur {
    public static void main(String[] args) {
        try {
            // Démarrer JMS (notifications de victoire)
            ServeurJMS jms = new ServeurJMS();
            jms.start();
            System.out.println("Serveur JMS prêt");

            // Démarrer RMI (logique principale du jeu)
            ServeurRMI rmi = new ServeurRMI();
            rmi.start(jms);
            System.out.println("Serveur RMI prêt");

            // Démarrer UDP (chat uniquement)
            ServeurUDP udp = new ServeurUDP(6000);
            udp.start();
            System.out.println("Serveur UDP démarré (port 6000)");

            System.out.println("tous les serveurs sont prêts !\n");
            System.out.println("RMI : port 1099 ");
            System.out.println("UDP : port 6000");
            System.out.println("JMS : tcp://localhost:61616 (notifications)");

        } catch (Exception e) {
            System.err.println("Erreur démarrage serveur : " + e.getMessage());
            e.printStackTrace();
        }
    }
}