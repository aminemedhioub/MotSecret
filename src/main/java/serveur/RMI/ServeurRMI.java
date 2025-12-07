package serveur.RMI;

import serveur.JMS.ServeurJMS;

import java.io.BufferedReader;
import java.io.FileReader;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class ServeurRMI implements InterfaceRMI {

    private String motSecret;
    private final List<String> mots = new ArrayList<>();

    // État individuel par joueur
    private final Map<String, String> etatParJoueur = new ConcurrentHashMap<>();
    private final Map<String, Set<Character>> misplacedParJoueur = new ConcurrentHashMap<>();
    private final Map<String, Set<Character>> inexistantParJoueur = new ConcurrentHashMap<>();

    // Scores (mis à jour de manière non cumulative)
    private final Map<String, Integer> bienPlace = new ConcurrentHashMap<>();
    private final Map<String, Integer> malPlace = new ConcurrentHashMap<>();

    // Victoire
    private volatile boolean partieTerminee = false;
    private volatile String gagnant = null;

    private ServeurJMS jmsServer;

    public ServeurRMI() {
        chargerMots();
        choisirMotSecret();
    }

    public void setJMS(ServeurJMS jms) {
        this.jmsServer = jms;
    }

    private void chargerMots() {
        try (BufferedReader br = new BufferedReader(new FileReader("src/main/resources/mots.txt"))) {
            String line;
            while ((line = br.readLine()) != null) {
                mots.add(line.trim().toUpperCase());
            }
        } catch (Exception e) {
            System.out.println("Erreur lecture mots.txt : " + e.getMessage());

        }
    }

    private void choisirMotSecret() {
        if (!mots.isEmpty()) {
            motSecret = mots.get(new Random().nextInt(mots.size()));
            System.out.println("Mot secret choisi : " + motSecret);
        }
    }

    @Override
    public synchronized String inscrireJoueur(String pseudo) throws RemoteException {
        if (pseudo == null || pseudo.isBlank()) {
            pseudo = "Joueur" + new Random().nextInt(999);
        }

        // Initialiser l'état du joueur
        etatParJoueur.put(pseudo, motSecret.replaceAll(".", "-"));
        misplacedParJoueur.put(pseudo, ConcurrentHashMap.newKeySet());
        inexistantParJoueur.put(pseudo, ConcurrentHashMap.newKeySet());
        bienPlace.put(pseudo, 0);
        malPlace.put(pseudo, 0);

        System.out.println("Joueur inscrit : " + pseudo);
        return "Bienvenue " + pseudo + " !";
    }

    @Override
    public synchronized ResultatProposition proposer(String pseudo, String proposition) throws RemoteException {
        if (partieTerminee) {
            return new ResultatProposition(false, etatParJoueur.get(pseudo),
                    new ArrayList<>(misplacedParJoueur.get(pseudo).stream().map(String::valueOf).toList()),
                    new ArrayList<>(inexistantParJoueur.get(pseudo).stream().map(String::valueOf).toList()),
                    "La partie est terminée. Gagnant : " + gagnant, 0, 0);
        }

        proposition = proposition.trim().toUpperCase();
        if (proposition.isEmpty()) {
            return new ResultatProposition(false, etatParJoueur.get(pseudo),
                    new ArrayList<>(misplacedParJoueur.get(pseudo).stream().map(String::valueOf).toList()),
                    new ArrayList<>(inexistantParJoueur.get(pseudo).stream().map(String::valueOf).toList()), // Correction: inexistantParJoueur
                    "Proposition vide", 0, 0);
        }

        System.out.println( pseudo + " propose : " + proposition);

        String etatActuel = etatParJoueur.get(pseudo);
        StringBuilder sb = new StringBuilder(etatActuel);
        Set<Character> misplaced = misplacedParJoueur.get(pseudo);
        Set<Character> inexistant = inexistantParJoueur.get(pseudo);

        int bienCountProposition = 0; // Points pour CETTE proposition
        int malCountProposition = 0; // Points pour CETTE proposition

        // --- Début Traitement de la Proposition ---

        // CAS 2 : Proposition d'un mot entier
        if (proposition.length() == motSecret.length()) {

            // Victoire immédiate
            if (proposition.equals(motSecret)) {
                etatParJoueur.put(pseudo, motSecret);
                partieTerminee = true;
                gagnant = pseudo;

                // Mise à jour des scores (non cumulatif)
                bienPlace.put(pseudo, motSecret.length());
                malPlace.put(pseudo, 0);

                String msg = pseudo + " a trouvé le mot : " + motSecret + " !";
                System.out.println("🎉 " + msg);

                if (jmsServer != null) {
                    jmsServer.envoyerNotification(msg);
                }

                return new ResultatProposition(true, motSecret,
                        new ArrayList<>(misplaced.stream().map(String::valueOf).toList()),
                        new ArrayList<>(inexistant.stream().map(String::valueOf).toList()),
                        "Victoire ! Vous avez trouvé le mot !", motSecret.length(), 0);
            }

            boolean[] usedInSecret = new boolean[motSecret.length()];

            // Calcul des bien placés
            for (int i = 0; i < proposition.length(); i++) {
                if (proposition.charAt(i) == motSecret.charAt(i)) {
                    // Mettre à jour l'état seulement si la position est encore masquée
                    if (etatActuel.charAt(i) == '-') {
                        sb.setCharAt(i, proposition.charAt(i));
                        bienCountProposition++;
                    }
                    usedInSecret[i] = true;
                }
            }

            // Calcul des mal placés et absents
            for (int i = 0; i < proposition.length(); i++) {
                if (proposition.charAt(i) != motSecret.charAt(i)) {
                    char c = proposition.charAt(i);
                    boolean isMalPlace = false;
                    for (int j = 0; j < motSecret.length(); j++) {
                        if (!usedInSecret[j] && motSecret.charAt(j) == c) {
                            malCountProposition++;
                            misplaced.add(c);
                            usedInSecret[j] = true;
                            isMalPlace = true;
                            break;
                        }
                    }
                    if (!isMalPlace) {
                        inexistant.add(c);
                    }
                }
            }
        }
        // CAS 1 : Proposition d'une seule lettre
        else if (proposition.length() == 1) {
            char c = proposition.charAt(0);
            boolean found = false;
            boolean[] usedInSecret = new boolean[motSecret.length()];

            // Bien placées
            for (int i = 0; i < motSecret.length(); i++) {
                if (etatActuel.charAt(i) != '-') {
                    usedInSecret[i] = true; // Empêche de compter les lettres déjà trouvées
                }

                if (motSecret.charAt(i) == c && etatActuel.charAt(i) == '-') {
                    sb.setCharAt(i, c);
                    found = true;
                    bienCountProposition++;
                    usedInSecret[i] = true;
                }
            }

            // Mal placées
            if (!found && motSecret.contains(String.valueOf(c))) {
                // S'assurer que la lettre n'est pas déjà dans l'état du mot (bien placée par une proposition précédente)
                if (etatActuel.indexOf(c) == -1) {
                    misplaced.add(c);
                    malCountProposition = 1;
                }
            }

            // Absentes
            if (!found && !motSecret.contains(String.valueOf(c))) {
                inexistant.add(c);
            }
        }
        // --- Fin Traitement de la Proposition ---

        // Mise à jour de l'état du mot pour le joueur
        etatParJoueur.put(pseudo, sb.toString());

        // --- MISE À JOUR NON CUMULATIVE DES SCORES POUR LE CLASSEMENT ---
        // 1. Score Bien Placé : compte le nombre de lettres non masquées dans l'état du mot.
        long totalBienTrouve = etatParJoueur.get(pseudo).chars().filter(c -> c != '-').count();
        bienPlace.put(pseudo, (int) totalBienTrouve);

        // 2. Score Mal Placé : nombre de lettres distinctes dans l'ensemble "misplaced".
        malPlace.put(pseudo, misplacedParJoueur.get(pseudo).size());
        // -----------------------------------------------------

        String message = "Mot proposé :"+ proposition;

        return new ResultatProposition(false, sb.toString(),
                new ArrayList<>(misplaced.stream().map(String::valueOf).toList()),
                new ArrayList<>(inexistant.stream().map(String::valueOf).toList()),
                message, bienCountProposition, malCountProposition);
    }

    @Override
    public String getEtatMot(String pseudo) throws RemoteException {
        return etatParJoueur.getOrDefault(pseudo, motSecret.replaceAll(".", "-"));
    }

    @Override
    public List<String> getLettresMalPlacees(String pseudo) throws RemoteException {
        Set<Character> set = misplacedParJoueur.get(pseudo);
        if (set == null) return new ArrayList<>();
        return set.stream().map(String::valueOf).collect(Collectors.toList());
    }

    @Override
    public List<String> getLettresAbsentes(String pseudo) throws RemoteException {
        Set<Character> set = inexistantParJoueur.get(pseudo);
        if (set == null) return new ArrayList<>();
        return set.stream().map(String::valueOf).collect(Collectors.toList());
    }

    @Override
    public synchronized List<String> getClassement() throws RemoteException {
        return bienPlace.keySet().stream()
                .sorted((a, b) -> {
                    // Tri UNIQUEMENT par nombre de lettres BIEN PLACÉES (descendant)
                    return Integer.compare(bienPlace.getOrDefault(b, 0), bienPlace.getOrDefault(a, 0));
                })
                .map(j -> j + " → Bien : " + bienPlace.getOrDefault(j, 0)) // Suppression de l'affichage du score 'Mal'
                .collect(Collectors.toList());
    }

    @Override
    public boolean isPartieTerminee() throws RemoteException {
        return partieTerminee;
    }

    @Override
    public String getGagnant() throws RemoteException {
        return gagnant;
    }

    public void start(ServeurJMS jms) throws Exception {
        this.jmsServer = jms;
        InterfaceRMI stub = (InterfaceRMI) UnicastRemoteObject.exportObject(this, 0);
        Registry registry = LocateRegistry.createRegistry(1099);
        registry.rebind("RMIJeu", stub);
        System.out.println(" Serveur RMI démarré (port 1099)");
    }
}