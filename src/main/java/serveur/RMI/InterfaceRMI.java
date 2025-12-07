package serveur.RMI;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface InterfaceRMI extends Remote {

    // Inscription d'un joueur et récupération de l'état initial
    String inscrireJoueur(String pseudo) throws RemoteException;

    // Proposer une lettre ou un mot
    ResultatProposition proposer(String pseudo, String proposition) throws RemoteException;

    // Obtenir l'état actuel du mot masqué pour un joueur
    String getEtatMot(String pseudo) throws RemoteException;

    // Obtenir les lettres mal placées d'un joueur
    List<String> getLettresMalPlacees(String pseudo) throws RemoteException;

    // Obtenir les lettres absentes d'un joueur
    List<String> getLettresAbsentes(String pseudo) throws RemoteException;

    // Obtenir le classement
    List<String> getClassement() throws RemoteException;

    // Vérifier si la partie est terminée
    boolean isPartieTerminee() throws RemoteException;

    // Obtenir le gagnant (si victoire)
    String getGagnant() throws RemoteException;
}


