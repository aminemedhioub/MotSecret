package client.RMI;

import serveur.RMI.InterfaceRMI;
import serveur.RMI.ResultatProposition;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;

public class RMIClient {
    private final InterfaceRMI stub;

    public RMIClient() throws Exception {
        Registry registry = LocateRegistry.getRegistry("localhost", 1099);
        stub = (InterfaceRMI) registry.lookup("RMIJeu");
    }

    // Inscription
    public String inscrireJoueur(String pseudo) throws Exception {
        return stub.inscrireJoueur(pseudo);
    }

    // Proposer une lettre ou un mot
    public ResultatProposition proposer(String pseudo, String proposition) throws Exception {
        return stub.proposer(pseudo, proposition);
    }

    // Récupérer l'état actuel du mot
    public String getEtatMot(String pseudo) throws Exception {
        return stub.getEtatMot(pseudo);
    }

    // Lettres mal placées
    public List<String> getLettresMalPlacees(String pseudo) throws Exception {
        return stub.getLettresMalPlacees(pseudo);
    }

    // Lettres absentes
    public List<String> getLettresAbsentes(String pseudo) throws Exception {
        return stub.getLettresAbsentes(pseudo);
    }

    public List<String> getClassement() throws Exception {
        return stub.getClassement();
    }

    // Partie terminée
    public boolean isPartieTerminee() throws Exception {
        return stub.isPartieTerminee();
    }

    // Gagnant
    public String getGagnant() throws Exception {
        return stub.getGagnant();
    }
}