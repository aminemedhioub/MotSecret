package client.gui;

import client.JMS.JMSClient;
import client.RMI.RMIClient;
import client.UDP.UDPClient;

import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;

public class GameUI extends Application {

    private UDPClient udp;
    private JMSClient jms;
    private RMIClient rmi;

    private HBox wordContainer;
    private HBox misplacedContainer, inexistantContainer;
    private VBox chatContainer;
    private ScrollPane chatScroll;
    private String nom = "";
    private boolean fini = false;
    private Stage victoryStage = null;
    private Label statusLabel;
    private ProgressBar progressBar;
    private Timeline progressTimeline;

    // Couleurs modernes sombres
    private static final String BG_PRIMARY = "#0a0e27";
    private static final String BG_SECONDARY = "#151932";
    private static final String BG_CARD = "#1a1f3a";
    private static final String ACCENT_PRIMARY = "#00ff87";
    private static final String ACCENT_SECONDARY = "#60efff";
    private static final String ACCENT_DANGER = "#ff6b6b";
    private static final String ACCENT_WARNING = "#ffd93d";
    private static final String TEXT_PRIMARY = "#e4e4e7";
    private static final String TEXT_SECONDARY = "#a1a1aa";

    @Override
    public void start(Stage stage) throws Exception {

        // Connexion RMI (principal)
        try {
            rmi = new RMIClient();
        } catch (Exception e) {
            showError("Impossible de se connecter au serveur RMI");
            System.exit(1);
        }

        // UDP pour le chat
        udp = new UDPClient("localhost", 6000);

        // JMS pour les notifications de victoire
        jms = new JMSClient();
        jms.setOnMessage(msg -> Platform.runLater(() -> popupVictoire(msg)));
        jms.start();

        // === Pseudo ===
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Authentification");
        dialog.setHeaderText("Bienvenue dans Devine le Mot");
        dialog.setContentText("Entrez votre pseudo :");

        dialog.getDialogPane().setStyle(
                "-fx-background-color: " + BG_SECONDARY + ";" +
                        "-fx-font-family: 'Inter', 'Segoe UI';" +
                        "-fx-text-fill: " + TEXT_PRIMARY + ";"
        );
        Optional<String> res = dialog.showAndWait();
        if (res.isEmpty() || res.get().trim().isEmpty()) System.exit(0);
        nom = res.get().trim();

        // Inscription RMI
        String bienvenue = rmi.inscrireJoueur(nom);
        System.out.println(bienvenue);
        Platform.runLater(() -> {
            addChatMessage("Serveur", "Bienvenue " + nom + " ! Le jeu commence maintenant.", ACCENT_SECONDARY);
        });
        // === Layout principal ===
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");

        // === Header ===
        VBox header = createHeader();
        root.setTop(header);

        // === Zone centrale ===
        VBox centerZone = new VBox(40);
        centerZone.setAlignment(Pos.CENTER);
        centerZone.setPadding(new Insets(50, 40, 40, 40));

        // Progress bar animée
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(600);
        progressBar.setPrefHeight(8);
        progressBar.setStyle(
                "-fx-accent: linear-gradient(to right, " + ACCENT_PRIMARY + ", " + ACCENT_SECONDARY + ");" +
                        "-fx-background-color: " + BG_SECONDARY + ";" +
                        "-fx-background-radius: 10;"
        );
        animateProgressBar();

        // Mot à deviner
        wordContainer = new HBox(15);
        wordContainer.setAlignment(Pos.CENTER);

        VBox wordBox = new VBox(20);
        wordBox.setAlignment(Pos.CENTER);

        Label wordLabel = new Label("MOT À DEVINER");
        wordLabel.setFont(Font.font("Inter", FontWeight.SEMI_BOLD, 12));
        wordLabel.setTextFill(Color.web(TEXT_SECONDARY));
        wordLabel.setStyle("-fx-letter-spacing: 3px;");

        wordBox.getChildren().addAll(wordLabel, wordContainer, progressBar);

        // Lettres status
        HBox statusRow = new HBox(30);
        statusRow.setAlignment(Pos.CENTER);

        misplacedContainer = new HBox(10);
        misplacedContainer.setAlignment(Pos.CENTER);
        VBox misplacedBox = createGlassCard("MAL PLACÉES", misplacedContainer, ACCENT_WARNING);

        inexistantContainer = new HBox(10);
        inexistantContainer.setAlignment(Pos.CENTER);
        VBox inexistantBox = createGlassCard("ABSENTES", inexistantContainer, TEXT_SECONDARY);

        statusRow.getChildren().addAll(misplacedBox, inexistantBox);

        // Status message
        statusLabel = new Label("⚡ Prêt à jouer");
        statusLabel.setFont(Font.font("Inter", FontWeight.MEDIUM, 14));
        statusLabel.setTextFill(Color.web(ACCENT_SECONDARY));

        centerZone.getChildren().addAll(wordBox, statusRow, statusLabel);

        StackPane centerStack = new StackPane(centerZone);
        root.setCenter(centerStack);

        // === Zone de proposition ===
        HBox propZone = createPropositionZone();

        VBox bottomZone = new VBox(propZone);
        bottomZone.setStyle(
                "-fx-background-color: " + BG_SECONDARY + ";" +
                        "-fx-border-color: rgba(96, 239, 255, 0.2);" +
                        "-fx-border-width: 1 0 0 0;"
        );
        root.setBottom(bottomZone);

        // === Sidebar ===
        VBox sidebar = createSidebar();
        root.setRight(sidebar);

        // === Scene ===
        Scene scene = new Scene(root, 1200, 750);
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.setTitle("Devine le Mot • " + nom);
        stage.getIcons().add(new Image("https://img.icons8.com/fluency/512/trophy.png"));

        // Animation d'entrée
        FadeTransition fadeIn = new FadeTransition(Duration.seconds(0.8), root);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        fadeIn.play();

        stage.show();

        // Récupération initiale de l'état via RMI
        rafraichirEtatJeu();

        // === Polling RMI périodique (toutes les 2 secondes) ===
        Timeline pollRMI = new Timeline(new KeyFrame(Duration.seconds(2), e -> rafraichirEtatJeu()));
        pollRMI.setCycleCount(Timeline.INDEFINITE);
        pollRMI.play();

        // === Réception UDP (chat) ===
        udp.setOnMessage(m -> Platform.runLater(() -> {
            String[] parts = m.split("]", 2);
            if (parts.length == 2) {
                String sender = parts[0].substring(1);
                String text = parts[1].trim();
                addChatMessage(sender, text, sender.equals(nom) ? ACCENT_PRIMARY : ACCENT_SECONDARY);
            }
        }));
    }

    // Rafraîchir l'état du jeu via RMI
    private void rafraichirEtatJeu() {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String etat = rmi.getEtatMot(nom);
                List<String> mal = rmi.getLettresMalPlacees(nom);
                List<String> abs = rmi.getLettresAbsentes(nom);

                Platform.runLater(() -> {
                    updateWord(etat);
                    updateLettres(misplacedContainer, String.join(" ", mal), ACCENT_WARNING);
                    updateLettres(inexistantContainer, String.join(" ", abs), TEXT_SECONDARY);
                });

            } catch (Exception e) {
                System.err.println("Erreur rafraîchissement RMI : " + e.getMessage());
            }
        });
    }

    // UI COMPONENTS
    private VBox createHeader() {
        VBox header = new VBox(12);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(30, 20, 25, 20));
        header.setStyle(
                "-fx-background-color: " + BG_SECONDARY + ";" +
                        "-fx-border-color: rgba(96, 239, 255, 0.15);" +
                        "-fx-border-width: 0 0 1 0;"
        );

        Text title = new Text("Mot Secret");
        title.setFont(Font.font("Inter", FontWeight.BLACK, 42));
        title.setFill(Color.web(ACCENT_PRIMARY));
        title.setStyle("-fx-letter-spacing: 4px;");

        DropShadow neonEffect = new DropShadow();
        neonEffect.setColor(Color.web(ACCENT_PRIMARY, 0.4));
        neonEffect.setRadius(10);
        neonEffect.setSpread(0.2);
        title.setEffect(neonEffect);

        Timeline pulse = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(neonEffect.radiusProperty(), 8)),
                new KeyFrame(Duration.seconds(2), new KeyValue(neonEffect.radiusProperty(), 12)),
                new KeyFrame(Duration.seconds(4), new KeyValue(neonEffect.radiusProperty(), 8))
        );
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();

        HBox playerInfo = new HBox(20);
        playerInfo.setAlignment(Pos.CENTER);

        Label playerLabel = new Label("Joueur: " + nom);
        playerLabel.setFont(Font.font("Inter", FontWeight.MEDIUM, 13));
        playerLabel.setTextFill(Color.web(TEXT_SECONDARY));

        Label statusDot = new Label("● EN LIGNE");
        statusDot.setFont(Font.font("Inter", FontWeight.BOLD, 11));
        statusDot.setTextFill(Color.web(ACCENT_PRIMARY));

        playerInfo.getChildren().addAll(
                playerLabel, new Label("|") {{ setTextFill(Color.web(TEXT_SECONDARY)); }},
                statusDot);

        header.getChildren().addAll(title, playerInfo);
        return header;
    }

    private VBox createGlassCard(String titre, HBox content, String accentColor) {
        VBox card = new VBox(15);
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(240);
        card.setPrefHeight(110);
        card.setStyle(
                "-fx-background-color: rgba(26, 31, 58, 0.6);" +
                        "-fx-background-radius: 16;" +
                        "-fx-padding: 20;" +
                        "-fx-border-color: rgba(96, 239, 255, 0.2);" +
                        "-fx-border-width: 1;" +
                        "-fx-border-radius: 16;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0, 255, 135, 0.2), 10, 0, 0, 0);"
        );

        Label label = new Label(titre);
        label.setFont(Font.font("Inter", FontWeight.BOLD, 11));
        label.setTextFill(Color.web(accentColor));
        label.setStyle("-fx-letter-spacing: 2px;");

        card.getChildren().addAll(label, content);

        ScaleTransition enter = new ScaleTransition(Duration.seconds(0.3), card);
        enter.setFromX(0.9);
        enter.setFromY(0.9);
        enter.setToX(1.0);
        enter.setToY(1.0);
        enter.play();

        return card;
    }

    private HBox createPropositionZone() {
        HBox propZone = new HBox(20);
        propZone.setAlignment(Pos.CENTER);
        propZone.setPadding(new Insets(25, 40, 25, 40));

        TextField propInput = new TextField();
        propInput.setPromptText("Entrez une lettre ou un mot...");
        propInput.setStyle(
                "-fx-background-color: " + BG_CARD + ";" +
                        "-fx-text-fill: " + TEXT_PRIMARY + ";" +
                        "-fx-font-family: 'Inter';" +
                        "-fx-font-size: 15;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 16 20;" +
                        "-fx-border-color: rgba(96, 239, 255, 0.3);" +
                        "-fx-border-width: 1.5;" +
                        "-fx-border-radius: 12;" +
                        "-fx-prompt-text-fill: " + TEXT_SECONDARY + ";"
        );
        propInput.setPrefWidth(450);

        propInput.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                propInput.setStyle(propInput.getStyle() +
                        "-fx-border-color: " + ACCENT_PRIMARY + ";" +
                        "-fx-effect: dropshadow(gaussian, " + ACCENT_PRIMARY + ", 15, 0.5, 0, 0);"
                );
            } else {
                propInput.setStyle(propInput.getStyle().replace(
                        "-fx-border-color: " + ACCENT_PRIMARY,
                        "-fx-border-color: rgba(96, 239, 255, 0.3)"
                ));
            }
        });

        Button propBtn = createNeonButton("PROPOSER →", ACCENT_PRIMARY, ACCENT_SECONDARY);
        propBtn.setOnAction(e -> proposer(propInput));

        propZone.getChildren().addAll(propInput, propBtn);
        return propZone;
    }

    private Button createNeonButton(String text, String color1, String color2) {
        Button btn = new Button(text);
        btn.setStyle(
                "-fx-background-color: linear-gradient(135deg, " + color1 + ", " + color2 + ");" +
                        "-fx-text-fill: " + BG_PRIMARY + ";" +
                        "-fx-font-family: 'Inter';" +
                        "-fx-font-weight: bold;" +
                        "-fx-font-size: 14;" +
                        "-fx-padding: 16 32;" +
                        "-fx-background-radius: 12;" +
                        "-fx-cursor: hand;" +
                        "-fx-letter-spacing: 1px;"
        );

        DropShadow glow = new DropShadow();
        glow.setColor(Color.web(color1, 0.5));
        glow.setRadius(12);
        glow.setSpread(0.4);
        btn.setEffect(glow);

        btn.setOnMouseEntered(e -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(200), btn);
            scale.setToX(1.05);
            scale.setToY(1.05);
            scale.play();

            Timeline glowAnim = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(glow.radiusProperty(), 12)),
                    new KeyFrame(Duration.millis(200), new KeyValue(glow.radiusProperty(), 18))
            );
            glowAnim.play();
        });

        btn.setOnMouseExited(e -> {
            ScaleTransition scale = new ScaleTransition(Duration.millis(200), btn);
            scale.setToX(1.0);
            scale.setToY(1.0);
            scale.play();

            Timeline glowAnim = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(glow.radiusProperty(), 18)),
                    new KeyFrame(Duration.millis(200), new KeyValue(glow.radiusProperty(), 12))
            );
            glowAnim.play();
        });

        return btn;
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(0);
        sidebar.setPrefWidth(350);
        sidebar.setStyle(
                "-fx-background-color: " + BG_SECONDARY + ";" +
                        "-fx-border-color: rgba(96, 239, 255, 0.15);" +
                        "-fx-border-width: 0 0 0 1;"
        );

        HBox chatHeader = new HBox(10);
        chatHeader.setAlignment(Pos.CENTER_LEFT);
        chatHeader.setPadding(new Insets(25, 20, 20, 20));
        chatHeader.setStyle("-fx-border-color: rgba(96, 239, 255, 0.1); -fx-border-width: 0 0 1 0;");

        Circle onlineDot = new Circle(5, Color.web(ACCENT_PRIMARY));
        Timeline blink = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(onlineDot.opacityProperty(), 1)),
                new KeyFrame(Duration.seconds(1), new KeyValue(onlineDot.opacityProperty(), 0.3)),
                new KeyFrame(Duration.seconds(2), new KeyValue(onlineDot.opacityProperty(), 1))
        );
        blink.setCycleCount(Animation.INDEFINITE);
        blink.play();

        Label chatTitle = new Label("CHAT GLOBAL");
        chatTitle.setFont(Font.font("Inter", FontWeight.BOLD, 13));
        chatTitle.setTextFill(Color.web(TEXT_PRIMARY));
        chatTitle.setStyle("-fx-letter-spacing: 1.5px;");

        chatHeader.getChildren().addAll(onlineDot, chatTitle);

        chatScroll = new ScrollPane();
        chatScroll.setFitToWidth(true);
        chatScroll.setStyle("-fx-background: " + BG_SECONDARY + "; -fx-background-color: transparent;");
        chatScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        chatScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(chatScroll, Priority.ALWAYS);

        chatContainer = new VBox(15);
        chatContainer.setPadding(new Insets(20));
        chatContainer.setStyle("-fx-background-color: " + BG_SECONDARY + ";");
        chatScroll.setContent(chatContainer);

        HBox chatInputBox = new HBox(12);
        chatInputBox.setPadding(new Insets(20));
        chatInputBox.setAlignment(Pos.CENTER);
        chatInputBox.setStyle("-fx-border-color: rgba(96, 239, 255, 0.1); -fx-border-width: 1 0 0 0;");

        TextField chatInput = new TextField();
        chatInput.setPromptText("Message...");
        chatInput.setStyle(
                "-fx-background-color: " + BG_CARD + ";" +
                        "-fx-text-fill: " + TEXT_PRIMARY + ";" +
                        "-fx-font-size: 13;" +
                        "-fx-background-radius: 25;" +
                        "-fx-padding: 12 18;" +
                        "-fx-border-color: transparent;" +
                        "-fx-prompt-text-fill: " + TEXT_SECONDARY + ";"
        );
        HBox.setHgrow(chatInput, Priority.ALWAYS);

        Button sendBtn = new Button("→");
        sendBtn.setStyle(
                "-fx-background-color: linear-gradient(135deg, " + ACCENT_PRIMARY + ", " + ACCENT_SECONDARY + ");" +
                        "-fx-text-fill: " + BG_PRIMARY + ";" +
                        "-fx-font-size: 18;" +
                        "-fx-font-weight: bold;" +
                        "-fx-background-radius: 25;" +
                        "-fx-padding: 10 18;" +
                        "-fx-cursor: hand;"
        );
        sendBtn.setOnAction(e -> envoyerChat(chatInput));

        chatInputBox.getChildren().addAll(chatInput, sendBtn);

        Button classementBtn = createNeonButton("🏆 CLASSEMENT", ACCENT_WARNING, "#ff9a00");
        classementBtn.setMaxWidth(Double.MAX_VALUE);
        classementBtn.setOnAction(e -> rafraichirClassement());

        VBox classementBox = new VBox(classementBtn);
        classementBox.setPadding(new Insets(20));
        classementBox.setStyle("-fx-border-color: rgba(96, 239, 255, 0.1); -fx-border-width: 1 0 0 0;");

        sidebar.getChildren().addAll(chatHeader, chatScroll, chatInputBox, classementBox);
        return sidebar;
    }

    // =========================== VICTOIRE ===========================
    private void popupVictoire(String msg) {
        if (fini) return;
        fini = true;

        addChatMessage("🎉 VICTOIRE", msg, ACCENT_WARNING);

        String gagnant = msg.contains(" a trouvé")
                ? msg.split(" a trouvé")[0].trim()
                : "Champion";

        Platform.runLater(() -> {
            updateStatus("🏆 " + gagnant + " a remporté la victoire !", ACCENT_PRIMARY);
            progressBar.setProgress(1.0);
            if (progressTimeline != null) {
                progressTimeline.stop();
            }
        });

        if (victoryStage != null && victoryStage.isShowing()) return;

        victoryStage = new Stage();
        victoryStage.initOwner(wordContainer.getScene().getWindow());
        victoryStage.setTitle("VICTOIRE");

        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: " + BG_PRIMARY + ";");

        Pane particlesPane = new Pane();
        Pane raysPane = new Pane();
        lancerParticules(particlesPane);
        lancerRayons(raysPane);
        root.getChildren().addAll(raysPane, particlesPane);

        VBox content = new VBox(35);
        content.setAlignment(Pos.CENTER);

        Circle glowCircle = new Circle(120);
        glowCircle.setFill(Color.TRANSPARENT);
        glowCircle.setStroke(Color.web(ACCENT_PRIMARY));
        glowCircle.setStrokeWidth(4);

        DropShadow circleGlow = new DropShadow();
        circleGlow.setColor(Color.web(ACCENT_PRIMARY, 0.5));
        circleGlow.setRadius(25);
        circleGlow.setSpread(0.4);
        glowCircle.setEffect(circleGlow);

        Text trophy = new Text("🏆");
        trophy.setFont(Font.font(100));

        StackPane trophyStack = new StackPane(glowCircle, trophy);

        RotateTransition rotateCircle = new RotateTransition(Duration.seconds(3), glowCircle);
        rotateCircle.setByAngle(360);
        rotateCircle.setCycleCount(Animation.INDEFINITE);
        rotateCircle.play();

        ScaleTransition scaleTrophy = new ScaleTransition(Duration.seconds(1.5), trophy);
        scaleTrophy.setFromX(0.8);
        scaleTrophy.setFromY(0.8);
        scaleTrophy.setToX(1.1);
        scaleTrophy.setToY(1.1);
        scaleTrophy.setAutoReverse(true);
        scaleTrophy.setCycleCount(Animation.INDEFINITE);
        scaleTrophy.play();

        Text winnerText = new Text(gagnant.toUpperCase());
        winnerText.setFont(Font.font("Inter", FontWeight.BLACK, 65));
        winnerText.setFill(Color.web(TEXT_PRIMARY));
        winnerText.setStyle("-fx-letter-spacing: 5px;");

        Text subText = new Text("REMPORTE LA VICTOIRE");
        subText.setFont(Font.font("Inter", FontWeight.SEMI_BOLD, 20));
        subText.setFill(Color.web(TEXT_SECONDARY));
        subText.setStyle("-fx-letter-spacing: 3px;");

        Button closeBtn = createNeonButton("CONTINUER", ACCENT_PRIMARY, ACCENT_SECONDARY);
        closeBtn.setPrefWidth(250);
        closeBtn.setOnAction(e -> {
            FadeTransition fadeOut = new FadeTransition(Duration.seconds(0.3), root);
            fadeOut.setFromValue(1);
            fadeOut.setToValue(0);
            fadeOut.setOnFinished(ev -> victoryStage.close());
            fadeOut.play();
        });

        content.getChildren().addAll(trophyStack, winnerText, subText, closeBtn);
        root.getChildren().add(content);

        Scene scene = new Scene(root, 800, 600);
        victoryStage.setScene(scene);

        FadeTransition fadeIn = new FadeTransition(Duration.seconds(0.5), root);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        victoryStage.show();
        fadeIn.play();
    }

    private void lancerParticules(Pane pane) {
        for (int i = 0; i < 120; i++) {
            Circle particle = new Circle(2 + Math.random() * 3);
            particle.setFill(Color.web(Math.random() > 0.5 ? ACCENT_PRIMARY : ACCENT_SECONDARY, 0.6));
            particle.setCenterX(Math.random() * 800);
            particle.setCenterY(Math.random() * 600);

            TranslateTransition move = new TranslateTransition(
                    Duration.seconds(3 + Math.random() * 4), particle);
            move.setByX((Math.random() - 0.5) * 200);
            move.setByY((Math.random() - 0.5) * 200);
            move.setAutoReverse(true);
            move.setCycleCount(Animation.INDEFINITE);

            FadeTransition fade = new FadeTransition(Duration.seconds(2), particle);
            fade.setFromValue(0.8);
            fade.setToValue(0.2);
            fade.setAutoReverse(true);
            fade.setCycleCount(Animation.INDEFINITE);

            move.play();
            fade.play();

            pane.getChildren().add(particle);
        }
    }

    private void lancerRayons(Pane pane) {
        for (int i = 0; i < 8; i++) {
            Rectangle ray = new Rectangle(3, 300);
            ray.setFill(Color.web(ACCENT_PRIMARY, 0.08));
            ray.setTranslateX(400);
            ray.setTranslateY(150);
            ray.setRotate(i * 45);

            FadeTransition fade = new FadeTransition(Duration.seconds(2), ray);
            fade.setFromValue(0.08);
            fade.setToValue(0.2);
            fade.setAutoReverse(true);
            fade.setCycleCount(Animation.INDEFINITE);
            fade.play();

            pane.getChildren().add(ray);
        }
    }

    // UPDATES & ANIMATIONS
    private void updateWord(String mask) {
        wordContainer.getChildren().clear();
        for (int i = 0; i < mask.length(); i++) {
            char c = mask.charAt(i);

            StackPane letterBox = new StackPane();
            letterBox.setPrefSize(70, 85);
            letterBox.setStyle(
                    "-fx-background-color: " + BG_CARD + ";" +
                            "-fx-background-radius: 14;" +
                            "-fx-border-color: " + (c == '-' ? "rgba(96, 239, 255, 0.2)" : ACCENT_PRIMARY) + ";" +
                            "-fx-border-width: 2;" +
                            "-fx-border-radius: 14;"
            );

            Text letter = new Text(c == '-' ? "" : String.valueOf(c));
            letter.setFont(Font.font("Inter", FontWeight.BOLD, 42));
            letter.setFill(Color.web(ACCENT_PRIMARY));

            if (c != '-') {
                DropShadow glow = new DropShadow(15, Color.web(ACCENT_PRIMARY, 0.4));
                glow.setSpread(0.3);
                letterBox.setEffect(glow);
            }

            letterBox.getChildren().add(letter);
            wordContainer.getChildren().add(letterBox);

            // --- DÉBUT RÉACTIVATION DE LA PETITE ANIMATION ---
            if (c != '-') {
                letterBox.setScaleX(0);
                letterBox.setScaleY(0);
                letterBox.setOpacity(0);

                // Apparition rapide (300ms)
                FadeTransition fade = new FadeTransition(Duration.millis(300), letterBox);
                fade.setFromValue(0);
                fade.setToValue(1);

                // Léger zoom/pulsation rapide (400ms)
                ScaleTransition scale = new ScaleTransition(Duration.millis(400), letterBox);
                scale.setFromX(0);
                scale.setFromY(0);
                scale.setToX(1.15);
                scale.setToY(1.15);
                scale.setAutoReverse(true);
                scale.setCycleCount(2);

                ParallelTransition anim = new ParallelTransition(fade, scale);
                anim.play(); // Pas de délai
            } else {
                // Animation simple d'apparition des cases vides (500ms)
                letterBox.setOpacity(0);
                FadeTransition fadeIn = new FadeTransition(Duration.millis(500), letterBox);
                fadeIn.setToValue(1);
                fadeIn.play();
            }
            // --- FIN RÉACTIVATION DE LA PETITE ANIMATION ---
        }
    }
    private void updateLettres(HBox container, String lettres, String color) {
        container.getChildren().clear();

        for (String s : lettres.split(" ")) {
            if (!s.isEmpty()) {
                Label badge = new Label(s);
                badge.setFont(Font.font("Inter", FontWeight.BOLD, 15));
                badge.setTextFill(Color.web(BG_PRIMARY));
                badge.setStyle(
                        "-fx-background-color: " + color + ";" +
                                "-fx-background-radius: 8;" +
                                "-fx-padding: 8 14;"
                );

                // J'ai conservé l'effet DropShadow/Glow pour le style
                DropShadow badgeGlow = new DropShadow();
                badgeGlow.setColor(Color.web(color, 0.4));
                badgeGlow.setRadius(8);
                badgeGlow.setSpread(0.3);
                badge.setEffect(badgeGlow);

                container.getChildren().add(badge);
            }
        }
    }
    private void addChatMessage(String sender, String text, String color) {
        VBox bubble = new VBox(5);
        bubble.setMaxWidth(280);

        Label senderLabel = new Label(sender);
        senderLabel.setFont(Font.font("Inter", FontWeight.BOLD, 11));
        senderLabel.setTextFill(Color.web(color));
        senderLabel.setStyle("-fx-letter-spacing: 0.5px;");

        Label msgLabel = new Label(text);
        msgLabel.setFont(Font.font("Inter", FontWeight.NORMAL, 13));
        msgLabel.setTextFill(Color.web(TEXT_PRIMARY));
        msgLabel.setWrapText(true);

        bubble.getChildren().addAll(senderLabel, msgLabel);

        boolean isMe = sender.equals(nom);
        bubble.setStyle(
                "-fx-background-color: " + (isMe ? "rgba(0, 255, 135, 0.15)" : BG_CARD) + ";" +
                        "-fx-background-radius: 16;" +
                        "-fx-padding: 12 16;" +
                        "-fx-border-color: " + (isMe ? "rgba(0, 255, 135, 0.3)" : "rgba(96, 239, 255, 0.2)") + ";" +
                        "-fx-border-width: 1;" +
                        "-fx-border-radius: 16;"
        );

        HBox container = new HBox(bubble);
        container.setAlignment(isMe ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(300), container);
        slide.setFromX(isMe ? 50 : -50);
        slide.setToX(0);

        FadeTransition fade = new FadeTransition(Duration.millis(300), container);
        fade.setFromValue(0);
        fade.setToValue(1);

        ParallelTransition enter = new ParallelTransition(slide, fade);
        enter.play();

        chatContainer.getChildren().add(container);

        Platform.runLater(() -> {
            chatScroll.layout();
            chatScroll.setVvalue(chatScroll.getVmax());
        });

        if (chatContainer.getChildren().size() > 100) {
            chatContainer.getChildren().remove(0);
        }
    }

    private void updateStatus(String message, String color) {
        statusLabel.setText("⚡ " + message);
        statusLabel.setTextFill(Color.web(color));

        FadeTransition fade = new FadeTransition(Duration.seconds(0.5), statusLabel);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    private void animateProgressBar() {
        progressTimeline = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(progressBar.progressProperty(), 0)),
                new KeyFrame(Duration.seconds(3), new KeyValue(progressBar.progressProperty(), 1))
        );
        progressTimeline.setCycleCount(Animation.INDEFINITE);
        progressTimeline.play();
    }

    private void proposer(TextField input) {
        if (fini) return;
        String t = input.getText().trim().toUpperCase();
        if (!t.isEmpty()) {
            input.clear();

            // Envoi via RMI
            Executors.newSingleThreadExecutor().execute(() -> {
                try {
                    Object resultatObj = rmi.proposer(nom, t);

                    // Utiliser la réflexion pour accéder aux champs sans importer la classe
                    Field victoireField = resultatObj.getClass().getField("victoire");
                    Field etatMotField = resultatObj.getClass().getField("etatMot");
                    Field malPlaceesField = resultatObj.getClass().getField("malPlacees");
                    Field absentesField = resultatObj.getClass().getField("absentes");
                    Field messageField = resultatObj.getClass().getField("message");

                    boolean victoire = (boolean) victoireField.get(resultatObj);
                    String etatMot = (String) etatMotField.get(resultatObj);
                    List<String> malPlacees = (List<String>) malPlaceesField.get(resultatObj);
                    List<String> absentes = (List<String>) absentesField.get(resultatObj);
                    String message = (String) messageField.get(resultatObj);

                    Platform.runLater(() -> {
                        updateWord(etatMot);
                        updateLettres(misplacedContainer, String.join(" ", malPlacees), ACCENT_WARNING);
                        updateLettres(inexistantContainer, String.join(" ", absentes), TEXT_SECONDARY);
                        updateStatus(message, victoire ? ACCENT_PRIMARY : ACCENT_SECONDARY);

                        if (victoire) {
                            fini = true;
                            progressBar.setProgress(1.0);
                            if (progressTimeline != null) {
                                progressTimeline.stop();
                            }
                        }
                    });

                } catch (Exception e) {
                    Platform.runLater(() -> updateStatus("Erreur de connexion RMI", ACCENT_DANGER));
                }
            });
        }
    }

    private void envoyerChat(TextField input) {
        String t = input.getText().trim();
        if (!t.isEmpty()) {
            try {
                udp.sendMessage("[" + nom + "] " + t);
            } catch (Exception ignored) {}
            input.clear();
        }
    }

    private void rafraichirClassement() {
        if (rmi == null) {
            addChatMessage("Système", "Service de classement indisponible", ACCENT_DANGER);
            return;
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                List<String> c = rmi.getClassement();
                Platform.runLater(() -> {
                    if (c.isEmpty()) {
                        addChatMessage("Classement", "Personne n'a joué pour l'instant.", TEXT_SECONDARY);
                    } else {
                        StringBuilder classementMessage = new StringBuilder("🏆 CLASSEMENT DE LA PARTIE :\n");
                        for (int i = 0; i < c.size(); i++) {
                            classementMessage.append((i + 1))
                                    .append(". ")
                                    .append(c.get(i))
                                    .append("\n");
                        }
                        addChatMessage("Classement", classementMessage.toString(), ACCENT_WARNING);
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() ->
                        addChatMessage("Erreur", "Impossible de charger le classement", ACCENT_DANGER));
            }
        });
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erreur");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @Override
    public void stop() throws Exception {
        if (udp != null) udp.close();
        if (jms != null) jms.shutdown();
    }

    public static void main(String[] args) {
        launch(args);
    }
}