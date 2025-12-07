package client;

import client.gui.GameUI;
import javafx.application.Application;

public class MainClient {
    public static void main(String[] args) {
        System.out.println("Lancement du client...");
        Application.launch(GameUI.class, args);
    }
}