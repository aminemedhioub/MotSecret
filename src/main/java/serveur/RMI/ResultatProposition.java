package serveur.RMI;

import java.io.Serializable;
import java.util.List;

//Classe de transfert de données pour encapsuler le résultat d'une proposition

public class ResultatProposition implements Serializable {
    private static final long serialVersionUID = 1L;

    public boolean victoire;
    public String etatMot;
    public List<String> malPlacees;
    public List<String> absentes;
    public String message;
    public int bienPlaces;
    public int malPlacesCount;

    public ResultatProposition() {
    }

    public ResultatProposition(boolean victoire, String etatMot, List<String> malPlacees,
                               List<String> absentes, String message, int bienPlaces, int malPlacesCount) {
        this.victoire = victoire;
        this.etatMot = etatMot;
        this.malPlacees = malPlacees;
        this.absentes = absentes;
        this.message = message;
        this.bienPlaces = bienPlaces;
        this.malPlacesCount = malPlacesCount;
    }

    @Override
    public String toString() {
        return "ResultatProposition{" +
                "victoire=" + victoire +
                ", etatMot='" + etatMot + '\'' +
                ", malPlacees=" + malPlacees +
                ", absentes=" + absentes +
                ", message='" + message + '\'' +
                ", bienPlaces=" + bienPlaces +
                ", malPlacesCount=" + malPlacesCount +
                '}';
    }
}