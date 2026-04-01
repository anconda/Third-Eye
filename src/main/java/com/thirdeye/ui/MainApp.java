package com.thirdeye.ui;

import com.thirdeye.crypto.PasswordGenerator;
import com.thirdeye.crypto.PasswordStrengthAnalyzer;
import com.thirdeye.crypto.PasswordStrengthAnalyzer.Strength;
import com.thirdeye.vault.Credential;
import com.thirdeye.vault.VaultManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.util.Duration;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.application.Platform;

public class MainApp extends Application {

    private VaultManager vaultManager;
    private Stage primaryStage;
    private ObservableList<Credential> masterData = FXCollections.observableArrayList();
    private Timeline clipboardTimer;

    // Shared vault-screen view state (set once per vault session)
    private ListView<Credential> sidebarList;
    private VBox detailContent;
    private Label sidebarCount;
    private java.util.prefs.Preferences prefs;

    private double xOffset = 0;
    private double yOffset = 0;

    private static final File VAULT_DIR = new File(".");

    @Override
    public void start(Stage primaryStage) {
        prefs = java.util.prefs.Preferences.userNodeForPackage(MainApp.class);
        setupSystemTray();
        this.primaryStage = primaryStage;
        this.vaultManager  = new VaultManager();
        primaryStage.setTitle("Third Eye");
        primaryStage.initStyle(StageStyle.UNDECORATED);
        showLoginScreen();
        primaryStage.show();
    }

    private void setupSystemTray() {
        if (!java.awt.SystemTray.isSupported()) return;
        Platform.setImplicitExit(false);
        try {
            java.awt.SystemTray tray = java.awt.SystemTray.getSystemTray();
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g2 = img.createGraphics();
            g2.setColor(new java.awt.Color(180, 106, 255));
            g2.fillOval(0, 0, 16, 16);
            g2.setColor(java.awt.Color.WHITE);
            g2.fillOval(4, 4, 8, 8);
            g2.dispose();

            java.awt.TrayIcon trayIcon = new java.awt.TrayIcon(img, "Third Eye");
            trayIcon.setImageAutoSize(true);
            trayIcon.addActionListener(e -> Platform.runLater(() -> {
                if (primaryStage != null) {
                    primaryStage.show();
                    primaryStage.toFront();
                }
            }));
            
            java.awt.PopupMenu popup = new java.awt.PopupMenu();
            java.awt.MenuItem exitItem = new java.awt.MenuItem("Exit Third Eye");
            exitItem.addActionListener(e -> {
                Platform.exit();
                System.exit(0);
            });
            popup.add(exitItem);
            trayIcon.setPopupMenu(popup);
            
            tray.add(trayIcon);
        } catch (java.awt.AWTException e) {
            e.printStackTrace();
        }
    }

    // ====================================================================
    // SECTION: LOGIN SCREEN
    // ====================================================================

    private void showLoginScreen() {
        // --- OPEN VAULT PANEL ---
        VBox openPanel = new VBox(20);
        openPanel.setAlignment(Pos.CENTER);
        
        Label unlockIcon = new Label("🔓"); unlockIcon.setStyle("-fx-font-size: 32px; -fx-text-fill: #e8deff;");
        Label unlockTitle = new Label("Access Vault"); unlockTitle.getStyleClass().add("panel-title");
        
        ComboBox<String> vaultPicker = new ComboBox<>();
        vaultPicker.setPromptText("— Select a Vault —");
        vaultPicker.setMaxWidth(Double.MAX_VALUE);
        refreshVaultPicker(vaultPicker);
        
        PasswordField unlockPassField = new PasswordField();
        unlockPassField.setPromptText("Master Password");
        unlockPassField.setMaxWidth(Double.MAX_VALUE);
        
        Label unlockStatus = new Label(); unlockStatus.setStyle("-fx-text-fill: #ff5f5f; -fx-font-size: 13px;");
        
        Button btnUnlock = new Button("Unlock  →");
        btnUnlock.getStyleClass().add("primary-btn");
        btnUnlock.setMaxWidth(Double.MAX_VALUE);
        btnUnlock.setOnAction(e -> {
            String selected = vaultPicker.getValue();
            if (selected == null) { unlockStatus.setText("Please select a vault."); return; }
            File f = new File(selected + ".vault");
            char[] pw = unlockPassField.getText().toCharArray();
            if (vaultManager.unlockVault(f, pw)) { showVaultScreen(selected); }
            else { unlockStatus.setText("Wrong password or corrupted vault."); }
            unlockPassField.setText("");
        });
        
        openPanel.getChildren().addAll(unlockIcon, unlockTitle, vaultPicker, unlockPassField, btnUnlock, unlockStatus);

        // --- CREATE VAULT PANEL ---
        VBox createPanel = new VBox(20);
        createPanel.setAlignment(Pos.CENTER);
        createPanel.setVisible(false);
        
        Label createIcon = new Label("🔮"); createIcon.setStyle("-fx-font-size: 32px; -fx-text-fill: #e8deff;");
        Label createTitle = new Label("New Vault"); createTitle.getStyleClass().add("panel-title");
        
        TextField vaultNameField = new TextField(); vaultNameField.setPromptText("Vault Name (e.g. Personal)");
        vaultNameField.setMaxWidth(Double.MAX_VALUE);
        PasswordField createPassField = new PasswordField();
        createPassField.setPromptText("Master Password (min. 4 chars)");
        createPassField.setMaxWidth(Double.MAX_VALUE);
        
        Label createStatus = new Label(); createStatus.setStyle("-fx-text-fill: #ff5f5f; -fx-font-size: 13px;");
        
        Button btnCreate = new Button("+ Create Vault");
        btnCreate.getStyleClass().add("accent-btn");
        btnCreate.setMaxWidth(Double.MAX_VALUE);
        btnCreate.setOnAction(e -> {
            String name = vaultNameField.getText().trim();
            if (name.isEmpty()) { createStatus.setText("Enter a vault name."); return; }
            if (name.matches(".*[\\\\/:*?\"<>|].*")) { createStatus.setText("Invalid characters in name."); return; }
            File f = new File(name + ".vault");
            if (f.exists()) { createStatus.setText("Vault already exists."); return; }
            char[] pw = createPassField.getText().toCharArray();
            if (pw.length < 4) { createStatus.setText("Password too short (min 4)."); return; }
            if (vaultManager.createVault(f, pw)) { createPassField.setText(""); vaultNameField.setText(""); showVaultScreen(name); }
            else { createStatus.setText("Error creating vault."); }
        });
        
        createPanel.getChildren().addAll(createIcon, createTitle, vaultNameField, createPassField, btnCreate, createStatus);

        // --- TOGGLE LOGIC ---
        StackPane cardContent = new StackPane(openPanel, createPanel);
        
        HBox toggleBox = new HBox(8);
        toggleBox.setAlignment(Pos.CENTER);
        Label switchLbl = new Label("Need a new vault?"); switchLbl.setStyle("-fx-text-fill: #6b5a8a; -fx-font-size: 13px;");
        Button switchBtn = new Button("Create One"); switchBtn.getStyleClass().add("ghost-btn");
        switchBtn.setStyle("-fx-text-fill: #b46aff; -fx-font-weight: bold; -fx-font-size: 13px;");
        toggleBox.getChildren().addAll(switchLbl, switchBtn);
        
        switchBtn.setOnAction(e -> {
            if (openPanel.isVisible()) {
                openPanel.setVisible(false); createPanel.setVisible(true);
                switchLbl.setText("Already have a vault?"); switchBtn.setText("Open It");
            } else {
                createPanel.setVisible(false); openPanel.setVisible(true);
                refreshVaultPicker(vaultPicker);
                switchLbl.setText("Need a new vault?"); switchBtn.setText("Create One");
            }
        });

        // --- GLASS CARD ---
        VBox glassCard = new VBox(40);
        glassCard.setAlignment(Pos.CENTER);
        glassCard.getStyleClass().add("login-glass-card");
        glassCard.getChildren().addAll(cardContent, toggleBox);

        // --- BRANDING ---
        VBox branding = new VBox(15);
        branding.setAlignment(Pos.CENTER);
        Label bigEye = new Label("👁"); bigEye.setStyle("-fx-font-size: 90px; -fx-effect: dropshadow(gaussian, rgba(180, 100, 255, 0.4), 30, 0, 0, 0);");
        Label appTitle = new Label("Third Eye"); appTitle.getStyleClass().add("title");
        Label appSub = new Label("See everything. Reveal nothing."); appSub.getStyleClass().add("login-tagline");
        branding.getChildren().addAll(bigEye, appTitle, appSub);

        // --- MAIN LAYOUT ---
        HBox layout = new HBox(80);
        layout.setAlignment(Pos.CENTER);
        layout.getStyleClass().add("login-root");
        layout.getChildren().addAll(branding, glassCard);

        Scene scene = createUndecoratedScene(layout, 900, 680);
        primaryStage.setScene(scene);
    }

    private void refreshVaultPicker(ComboBox<String> picker) {
        File[] vaultFiles = VAULT_DIR.listFiles((dir, name) -> name.endsWith(".vault"));
        picker.getItems().clear();
        if (vaultFiles != null && vaultFiles.length > 0) {
            List<String> names = Arrays.stream(vaultFiles)
                    .map(f -> f.getName().replace(".vault", "")).sorted().collect(Collectors.toList());
            picker.setItems(FXCollections.observableArrayList(names));
        }
    }

    // ====================================================================
    // SECTION: VAULT SCREEN — single-window panel layout
    // ====================================================================

    private void showVaultScreen(String vaultName) {
        BorderPane root = new BorderPane();
        root.getStyleClass().addAll("vault-pane", "vault-root");

        // ── TOP BAR ──────────────────────────────────────────────────────
        HBox topBar = new HBox(16);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(14, 24, 14, 24));
        topBar.getStyleClass().add("top-bar");

        Label lockIcon = new Label("🔒"); lockIcon.setStyle("-fx-font-size: 17px;");
        Label vaultLabel = new Label(vaultName);
        vaultLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #d4a8ff;");

        Region topSpacer = new Region(); HBox.setHgrow(topSpacer, Priority.ALWAYS);

        Button settingsBtn = new Button("⚙  Settings");
        settingsBtn.getStyleClass().add("ghost-btn");
        settingsBtn.setStyle("-fx-font-size: 13px; -fx-text-fill: #8a70b0;");

        Button lockBtn = new Button("🔓  Lock");
        lockBtn.getStyleClass().add("secondary-btn");
        lockBtn.setOnAction(e -> { vaultManager.lockVault(); masterData.clear(); showLoginScreen(); });

        topBar.getChildren().addAll(lockIcon, vaultLabel, topSpacer, settingsBtn, lockBtn);
        root.setTop(topBar);

        // ── LEFT SIDEBAR ─────────────────────────────────────────────────
        VBox sidebar = new VBox(0);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(290);
        sidebar.setMinWidth(240);
        sidebar.setMaxWidth(340);

        TextField searchField = new TextField();
        searchField.setPromptText("🔍  Search...");
        searchField.getStyleClass().add("search-field");
        VBox searchBox = new VBox(searchField);
        searchBox.getStyleClass().add("sidebar-search-box");
        searchBox.setPadding(new Insets(10, 12, 10, 12));

        masterData.setAll(vaultManager.getCredentials());
        FilteredList<Credential> filteredData = new FilteredList<>(masterData, p -> true);
        searchField.textProperty().addListener((obs, o, n) ->
                filteredData.setPredicate(c -> {
                    if (n == null || n.isEmpty()) return true;
                    String f = n.toLowerCase();
                    return c.getTitle().toLowerCase().contains(f) || c.getUsername().toLowerCase().contains(f);
                }));

        sidebarList = new ListView<>(filteredData);
        VBox.setVgrow(sidebarList, Priority.ALWAYS);
        sidebarList.getStyleClass().add("sidebar-list");
        sidebarList.setCellFactory(lv -> new SidebarCell());
        sidebarList.getSelectionModel().selectedItemProperty().addListener((obs, old, cred) -> {
            if (cred != null) renderDetail(cred);
        });

        // List empty state
        VBox listEmpty = new VBox(8); listEmpty.setAlignment(Pos.CENTER);
        listEmpty.setPadding(new Insets(40, 20, 40, 20));
        Label lei = new Label("🔐"); lei.setStyle("-fx-font-size: 30px;");
        Label leT = new Label("No credentials"); leT.setStyle("-fx-text-fill: #3a2a5a; -fx-font-size: 12px;");
        listEmpty.getChildren().addAll(lei, leT);
        BooleanBinding listEmptyB = Bindings.isEmpty(filteredData);
        listEmpty.visibleProperty().bind(listEmptyB); listEmpty.managedProperty().bind(listEmptyB);
        sidebarList.visibleProperty().bind(listEmptyB.not()); sidebarList.managedProperty().bind(listEmptyB.not());
        StackPane listArea = new StackPane(sidebarList, listEmpty);
        VBox.setVgrow(listArea, Priority.ALWAYS);

        // Sidebar bottom bar
        sidebarCount = new Label(); updateSidebarCount();
        sidebarCount.setStyle("-fx-font-size: 11px; -fx-text-fill: #4a3a6a;");
        Button btnAdd = new Button("+ New"); btnAdd.getStyleClass().add("primary-btn");
        btnAdd.setStyle("-fx-padding: 7px 16px; -fx-font-size: 13px;");
        btnAdd.setOnAction(e -> { sidebarList.getSelectionModel().clearSelection(); renderAddForm(); });
        Button btnImp = new Button("⬆"); btnImp.getStyleClass().add("ghost-btn");
        btnImp.setOnAction(e -> importCsv());
        Button btnExp = new Button("⬇"); btnExp.getStyleClass().add("ghost-btn");
        btnExp.setOnAction(e -> exportCsv());
        Region sbSpacer = new Region(); HBox.setHgrow(sbSpacer, Priority.ALWAYS);
        HBox sidebarBottom = new HBox(8, sidebarCount, sbSpacer, btnImp, btnExp, btnAdd);
        sidebarBottom.getStyleClass().add("sidebar-bottom");
        sidebarBottom.setAlignment(Pos.CENTER_LEFT);
        sidebarBottom.setPadding(new Insets(10, 12, 10, 12));

        sidebar.getChildren().addAll(searchBox, listArea, sidebarBottom);

        // ── RIGHT DETAIL PANEL ───────────────────────────────────────────
        detailContent = new VBox(0);
        detailContent.setFillWidth(true);
        detailContent.getStyleClass().add("detail-pane");
        ScrollPane detailScroll = new ScrollPane(detailContent);
        detailScroll.setFitToWidth(true);
        detailScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: transparent;");
        HBox.setHgrow(detailScroll, Priority.ALWAYS);

        renderWelcome();

        settingsBtn.setOnAction(e -> { sidebarList.getSelectionModel().clearSelection(); renderSettings(); });

        // Thin divider between sidebar and detail
        Region divider = new Region(); divider.setPrefWidth(1);
        divider.setStyle("-fx-background-color: #1e1040;");

        HBox mainArea = new HBox(0, sidebar, divider, detailScroll);
        mainArea.setFillHeight(true);
        root.setCenter(mainArea);

        Scene scene = createUndecoratedScene(root, 1050, 680);
        scene.setOnKeyPressed(e -> {
            if (e.isControlDown()) {
                if (e.getCode() == KeyCode.N) { sidebarList.getSelectionModel().clearSelection(); renderAddForm(); }
                else if (e.getCode() == KeyCode.F) searchField.requestFocus();
            }
        });
        primaryStage.setScene(scene);
    }

    // Sidebar list cell with category icon + strength color bar
    private class SidebarCell extends ListCell<Credential> {
        @Override protected void updateItem(Credential item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) { setGraphic(null); setText(null); return; }
            Strength s = PasswordStrengthAnalyzer.evaluate(item.getPassword());
            Region bar = new Region();
            bar.setPrefWidth(3); bar.setMinHeight(36);
            bar.setStyle("-fx-background-color: " + s.color + "; -fx-background-radius: 2px;");
            Label icon = new Label(getCategoryIcon(item.getTitle()));
            icon.setStyle("-fx-font-size: 20px; -fx-min-width: 30px;");
            Label name = new Label(item.getTitle().isEmpty() ? "Unnamed" : item.getTitle());
            name.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #e8deff;");
            Label user = new Label(item.getUsername());
            user.setStyle("-fx-font-size: 11px; -fx-text-fill: #5a4a7a;");
            VBox info = new VBox(2, name, user); HBox.setHgrow(info, Priority.ALWAYS);
            HBox cell = new HBox(10, bar, icon, info); cell.setAlignment(Pos.CENTER_LEFT);
            setGraphic(cell); setText(null);
        }
    }

    // ====================================================================
    // SECTION: RIGHT PANEL RENDERERS
    // ====================================================================

    private void renderWelcome() {
        detailContent.getChildren().clear();
        detailContent.setAlignment(Pos.CENTER);
        VBox box = new VBox(14); box.setAlignment(Pos.CENTER); box.setPadding(new Insets(80, 40, 80, 40));
        Label icon = new Label("👁"); icon.setStyle("-fx-font-size: 64px;");
        Label title = new Label("Select a Credential");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #3a2a5a;");
        Label sub = new Label("Pick one from the sidebar or press  Ctrl+N  to add new.");
        sub.setStyle("-fx-font-size: 13px; -fx-text-fill: #2a1a4a;");
        box.getChildren().addAll(icon, title, sub);
        VBox spacer = new VBox(); VBox.setVgrow(spacer, Priority.ALWAYS);
        detailContent.getChildren().addAll(spacer, box, new VBox(spacer.prefHeight(-1)));
    }

    private void renderSettings() {
        detailContent.getChildren().clear();
        detailContent.setAlignment(Pos.TOP_LEFT);

        // — Header —
        VBox header = new VBox(4);
        header.setPadding(new Insets(30, 36, 20, 36));
        Label heading = new Label("⚙ Settings");
        heading.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #d4a8ff;");
        Label sub = new Label("Customize your Third Eye experience");
        sub.setStyle("-fx-font-size: 13px; -fx-text-fill: #5a4a7a;");
        header.getChildren().addAll(heading, sub);

        // — Appearance Section —
        VBox appearanceSection = buildSettingsSection("🎨  Appearance");

        boolean lightModeOn = prefs.getBoolean("lightMode", false);
        HBox lightRow = buildToggleRow(
            "Light Mode",
            "Switch between dark (default) and light theme.",
            lightModeOn,
            (on) -> {
                prefs.putBoolean("lightMode", on);
                applyTheme(on);
            }
        );
        appearanceSection.getChildren().add(lightRow);

        // — Security Section —
        VBox securitySection = buildSettingsSection("🔒  Security");

        boolean breachOn = prefs.getBoolean("breachRadar", true);
        HBox breachRow = buildToggleRow(
            "Breach Radar",
            "Auto-scan credentials against HaveIBeenPwned when selected.",
            breachOn,
            (on) -> prefs.putBoolean("breachRadar", on)
        );

        boolean clipOn = prefs.getBoolean("clearClipboard", true);
        HBox clipRow = buildToggleRow(
            "Auto-Clear Clipboard",
            "Automatically clear copied passwords after 30 seconds.",
            clipOn,
            (on) -> prefs.putBoolean("clearClipboard", on)
        );
        securitySection.getChildren().addAll(breachRow, clipRow);

        // — System Section —
        VBox systemSection = buildSettingsSection("🖥  System");

        boolean trayOn = prefs.getBoolean("minimizeToTray", true);
        HBox trayRow = buildToggleRow(
            "Minimize to System Tray",
            "Send Third Eye to the system tray when the close button is pressed.",
            trayOn,
            (on) -> prefs.putBoolean("minimizeToTray", on)
        );
        systemSection.getChildren().add(trayRow);

        // — About —
        VBox aboutSection = buildSettingsSection("ℹ  About");
        Label versionLabel = new Label("Third Eye  v1.0   ·   AES-256-GCM Encrypted   ·   Zero-knowledge design");
        versionLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #4a3a6a; -fx-padding: 2px 38px 12px 38px;");
        aboutSection.getChildren().add(versionLabel);

        // — Stats Section —
        VBox statsSection = buildSettingsSection("📊  Vault Statistics");
        List<Credential> creds = vaultManager.getCredentials();
        int total = creds.size();
        long weak = creds.stream().filter(c -> { Strength s = PasswordStrengthAnalyzer.evaluate(c.getPassword()); return s == Strength.VERY_WEAK || s == Strength.WEAK; }).count();
        long strong = creds.stream().filter(c -> { Strength s = PasswordStrengthAnalyzer.evaluate(c.getPassword()); return s == Strength.STRONG || s == Strength.VERY_STRONG; }).count();
        Map<String, Long> freq = creds.stream().collect(Collectors.groupingBy(Credential::getPassword, Collectors.counting()));
        long dup = freq.values().stream().filter(v -> v > 1).mapToLong(Long::longValue).sum();

        HBox statCards = new HBox(12);
        statCards.setPadding(new Insets(10, 38, 14, 38));
        statCards.getChildren().addAll(
            buildMiniStatCard("🔑", "Total", String.valueOf(total), "#b46aff"),
            buildMiniStatCard("💪", "Strong", String.valueOf(strong), "#00e5a0"),
            buildMiniStatCard("⚠", "Weak", String.valueOf(weak), weak > 0 ? "#ff7a00" : "#00e5a0"),
            buildMiniStatCard("🔁", "Reused", String.valueOf(dup), dup > 0 ? "#ff3b3b" : "#00e5a0")
        );
        statsSection.getChildren().add(statCards);

        VBox all = new VBox(6, header, appearanceSection, securitySection, systemSection, statsSection, aboutSection);
        all.setFillWidth(true);
        detailContent.getChildren().add(all);
    }

    private VBox buildSettingsSection(String title) {
        VBox section = new VBox(0);
        Label lbl = new Label(title);
        lbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #6a50a0; -fx-padding: 18px 38px 6px 38px; -fx-letter-spacing: 0.5;");
        section.getChildren().add(lbl);
        return section;
    }

    private HBox buildToggleRow(String name, String desc, boolean initialValue, java.util.function.Consumer<Boolean> onToggle) {
        javafx.scene.control.CheckBox check = new javafx.scene.control.CheckBox();
        check.setSelected(initialValue);
        check.setStyle("-fx-cursor: hand;");

        Label nameLabel = new Label(name);
        nameLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #e8deff;");
        Label descLabel = new Label(desc);
        descLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #5a4a7a;");
        descLabel.setWrapText(true);

        VBox textGroup = new VBox(2, nameLabel, descLabel);
        HBox.setHgrow(textGroup, Priority.ALWAYS);

        HBox row = new HBox(16, textGroup, check);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12, 38, 12, 38));
        row.setStyle("-fx-background-color: transparent; -fx-border-color: transparent transparent #1e1040 transparent; -fx-border-width: 1px;");

        check.selectedProperty().addListener((obs, old, nv) -> onToggle.accept(nv));
        row.setOnMouseClicked(e -> { if (!check.isFocused()) check.setSelected(!check.isSelected()); });
        row.setStyle("-fx-background-color: transparent; -fx-cursor: hand; -fx-border-color: transparent transparent #1e1040 transparent; -fx-border-width: 1px;");
        row.setOnMouseEntered(e -> row.setStyle("-fx-background-color: rgba(80,40,120,0.15); -fx-cursor: hand; -fx-border-color: transparent transparent #1e1040 transparent; -fx-border-width: 1px;"));
        row.setOnMouseExited(e -> row.setStyle("-fx-background-color: transparent; -fx-cursor: hand; -fx-border-color: transparent transparent #1e1040 transparent; -fx-border-width: 1px;"));
        return row;
    }

    private void applyTheme(boolean lightMode) {
        Scene scene = primaryStage.getScene();
        if (scene == null) return;
        String lightCssUrl = getClass().getResource("/light-styles.css") != null
                ? getClass().getResource("/light-styles.css").toExternalForm() : null;
        if (lightMode && lightCssUrl != null) {
            if (!scene.getStylesheets().contains(lightCssUrl))
                scene.getStylesheets().add(lightCssUrl);
        } else if (lightCssUrl != null) {
            scene.getStylesheets().remove(lightCssUrl);
        }
    }

    private VBox buildMiniStatCard(String icon, String label, String value, String color) {
        VBox card = new VBox(4);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(14, 20, 14, 20));
        card.setMinWidth(90);
        card.setStyle(
            "-fx-background-color: rgba(30, 16, 64, 0.5);" +
            "-fx-border-color: " + color + "40;" +
            "-fx-border-radius: 12px;" +
            "-fx-background-radius: 12px;"
        );
        Label iconLbl = new Label(icon);
        iconLbl.setStyle("-fx-font-size: 20px;");
        Label valueLbl = new Label(value);
        valueLbl.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        Label nameLbl = new Label(label);
        nameLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #5a4a7a;");
        card.getChildren().addAll(iconLbl, valueLbl, nameLbl);
        return card;
    }

    private void renderAddForm() {
        renderForm(null);
    }

    private void renderDetail(Credential cred) {
        renderForm(cred);
    }

    private void renderStats() {
        detailContent.getChildren().clear();
        detailContent.setAlignment(Pos.TOP_LEFT);

        List<Credential> creds = vaultManager.getCredentials();
        int total = creds.size();
        long weak = creds.stream().filter(c -> { Strength s = PasswordStrengthAnalyzer.evaluate(c.getPassword()); return s == Strength.VERY_WEAK || s == Strength.WEAK; }).count();
        long strong = creds.stream().filter(c -> { Strength s = PasswordStrengthAnalyzer.evaluate(c.getPassword()); return s == Strength.STRONG || s == Strength.VERY_STRONG; }).count();
        Map<String, Long> freq = creds.stream().collect(Collectors.groupingBy(Credential::getPassword, Collectors.counting()));
        long dup = freq.values().stream().filter(v -> v > 1).mapToLong(Long::longValue).sum();

        HBox header = new HBox(12); header.getStyleClass().add("detail-header");
        header.setAlignment(Pos.CENTER_LEFT); header.setPadding(new Insets(20, 28, 20, 28));
        Label hi = new Label("📊"); hi.setStyle("-fx-font-size: 28px;");
        VBox ht = new VBox(3, styledLabel("Vault Statistics", "-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:#e8deff;"),
                styledLabel("A security snapshot of your vault", "-fx-font-size:12px;-fx-text-fill:#5a4a7a;"));
        Region hsp = new Region(); HBox.setHgrow(hsp, Priority.ALWAYS);
        Button backBtn = new Button("✕"); backBtn.getStyleClass().add("ghost-btn");
        backBtn.setOnAction(e -> renderWelcome());
        header.getChildren().addAll(hi, ht, hsp, backBtn);

        VBox rows = new VBox(0);
        rows.getChildren().addAll(
            buildStatRow("🔑  Total Credentials", String.valueOf(total),  "#b46aff"),
            buildStatRow("💪  Strong Passwords",  String.valueOf(strong),  "#00e5a0"),
            buildStatRow("⚠   Weak Passwords",    String.valueOf(weak),   weak  > 0 ? "#ff7a00" : "#00e5a0"),
            buildStatRow("🔁  Reused Passwords",  String.valueOf(dup),    dup   > 0 ? "#ff3b3b" : "#00e5a0")
        );
        detailContent.getChildren().addAll(header, rows);
    }

    // Core form renderer (isNew = cred == null)
    private void renderForm(Credential cred) {
        boolean isNew = (cred == null);
        detailContent.getChildren().clear();
        detailContent.setAlignment(Pos.TOP_LEFT);

        // ── HEADER ───────────────────────────────────────────────────────
        Label hIcon = new Label(isNew ? "✨" : getCategoryIcon(cred.getTitle()));
        hIcon.setStyle("-fx-font-size: 30px;");
        Label hTitle = new Label(isNew ? "New Credential" : (cred.getTitle().isEmpty() ? "Unnamed" : cred.getTitle()));
        hTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #e8deff;");
        Label hSub = new Label(isNew ? "Fill in the details below" : (cred.getUrl().isEmpty() ? cred.getUsername() : cred.getUrl()));
        hSub.setStyle("-fx-font-size: 12px; -fx-text-fill: #5a4a7a;");
        VBox hInfo = new VBox(3, hTitle, hSub); HBox.setHgrow(hInfo, Priority.ALWAYS);
        Region hSpacer = new Region(); HBox.setHgrow(hSpacer, Priority.ALWAYS);
        Button backBtn = new Button("✕"); backBtn.getStyleClass().add("ghost-btn");
        backBtn.setOnAction(e -> { sidebarList.getSelectionModel().clearSelection(); renderWelcome(); });
        HBox header = new HBox(14, hIcon, hInfo, hSpacer, backBtn);
        header.getStyleClass().add("detail-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(20, 24, 20, 24));

        // Keep header title in sync while typing
        // ── FORM BODY ────────────────────────────────────────────────────
        VBox form = new VBox(0); form.setPadding(new Insets(8, 28, 28, 28));

        TextField titleField = new TextField(isNew ? "" : cred.getTitle());
        titleField.setPromptText("e.g. Google, PayPal…");
        titleField.textProperty().addListener((o, ov, nv) -> { hTitle.setText(nv.isEmpty() ? "Unnamed" : nv); hIcon.setText(getCategoryIcon(nv)); });

        TextField userField = new TextField(isNew ? "" : cred.getUsername());
        userField.setPromptText("Username or email");

        // Password row
        PasswordField passField = new PasswordField();
        passField.setText(isNew ? "" : cred.getPassword());
        TextField passUnmasked = new TextField();
        passUnmasked.setManaged(false); passUnmasked.setVisible(false);
        passUnmasked.textProperty().bindBidirectional(passField.textProperty());

        Button eyeBtn = new Button("👁"); eyeBtn.getStyleClass().add("ghost-btn");
        eyeBtn.setOnAction(e -> {
            boolean show = !passUnmasked.isVisible();
            passUnmasked.setManaged(show); passUnmasked.setVisible(show);
            passField.setManaged(!show);  passField.setVisible(!show);
            eyeBtn.setText(show ? "🙈" : "👁");
        });
        Button copyBtn = new Button("📋"); copyBtn.getStyleClass().add("ghost-btn");
        copyBtn.setOnAction(e -> autoClearCopy(copyBtn, passField.getText()));
        Button genToggle = new Button("⚙ Gen"); genToggle.getStyleClass().add("ghost-btn");

        StackPane passStack = new StackPane(passField, passUnmasked);
        HBox.setHgrow(passStack, Priority.ALWAYS);
        HBox passRow = new HBox(6, passStack, eyeBtn, copyBtn, genToggle);
        passRow.setAlignment(Pos.CENTER);

        // Strength meter
        Node[] meter = buildStrengthMeter();
        Pane mFill = (Pane) meter[1]; Label mLabel = (Label) meter[2];
        if (!isNew) updateStrengthMeter(cred.getPassword(), mFill, mLabel);
        passField.textProperty().addListener((o, ov, nv) -> updateStrengthMeter(nv, mFill, mLabel));

        Label breachBadge = new Label("");
        breachBadge.setVisible(false); breachBadge.setManaged(false);
        if (!isNew && !cred.getPassword().isEmpty()) {
            breachBadge.setVisible(true); breachBadge.setManaged(true);
            breachBadge.setText("📡 Scanning...");
            breachBadge.getStyleClass().setAll("breach-scanning");
            javafx.concurrent.Task<Integer> breachTask = new javafx.concurrent.Task<>() {
                @Override protected Integer call() { return com.thirdeye.crypto.BreachScanner.checkPasswordFast(cred.getPassword()); }
            };
            breachTask.setOnSucceeded(ev -> {
                int breaches = breachTask.getValue();
                if (breaches > 0) {
                    breachBadge.setText("⚠ BREACHED (" + String.format("%,d", breaches) + ")");
                    breachBadge.getStyleClass().setAll("breach-danger");
                } else if (breaches == 0) {
                    breachBadge.setText("✓ Safe");
                    breachBadge.getStyleClass().setAll("breach-safe");
                } else {
                    breachBadge.setText("❌ Scan Failed");
                    breachBadge.getStyleClass().setAll("breach-scanning");
                }
            });
            Thread t = new Thread(breachTask);
            t.setDaemon(true);
            t.start();
        }

        HBox strengthRow = new HBox(10, (Pane) meter[0], mLabel, breachBadge);
        strengthRow.setAlignment(Pos.CENTER_LEFT);
        ((Pane) meter[0]).setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow((Pane) meter[0], Priority.ALWAYS);

        // Inline generator
        VBox genPanel = buildGeneratorInline(passField);
        genPanel.setVisible(false); genPanel.setManaged(false);
        genToggle.setOnAction(e -> {
            boolean show = !genPanel.isVisible();
            genPanel.setVisible(show); genPanel.setManaged(show);
            genToggle.setText(show ? "✕ Gen" : "⚙ Gen");
        });

        // Inline history
        VBox histPanel = (!isNew && !cred.getPasswordHistory().isEmpty())
                ? buildHistoryInline(cred) : null;
        if (!isNew && histPanel != null) {
            Button histToggle = new Button("📜 History (" + cred.getPasswordHistory().size() + ")");
            histToggle.getStyleClass().add("ghost-btn");
            histPanel.setVisible(false); histPanel.setManaged(false);
            histToggle.setOnAction(e -> {
                boolean show = !histPanel.isVisible();
                histPanel.setVisible(show); histPanel.setManaged(show);
            });
            passRow.getChildren().add(histToggle);
        }

        TextField urlField = new TextField(isNew ? "" : cred.getUrl());
        urlField.setPromptText("https://…");

        TextArea notesArea = new TextArea(isNew ? "" : cred.getNotes());
        notesArea.setPromptText("Notes (optional)");
        notesArea.setPrefRowCount(3); notesArea.setWrapText(true);

        // ── ACTION ROW ───────────────────────────────────────────────────
        Button saveBtn = new Button(isNew ? "✅  Add to Vault" : "💾  Save Changes");
        saveBtn.getStyleClass().add("primary-btn");
        HBox.setHgrow(saveBtn, Priority.ALWAYS); saveBtn.setMaxWidth(Double.MAX_VALUE);

        HBox actionRow = new HBox(12);
        actionRow.setPadding(new Insets(20, 0, 0, 0));

        // Inline delete confirm row (only for existing)
        HBox confirmRow = new HBox(12); confirmRow.setAlignment(Pos.CENTER_LEFT);
        confirmRow.setPadding(new Insets(20, 0, 0, 0));
        confirmRow.setVisible(false); confirmRow.setManaged(false);

        if (!isNew) {
            Button deleteBtn = new Button("🗑  Delete");
            deleteBtn.setStyle("-fx-background-color: transparent; -fx-border-color: #3a1a2a;" +
                    "-fx-text-fill: #7a3a4a; -fx-padding:10px 18px; -fx-border-radius:6px; -fx-cursor:hand;");

            Label confirmMsg = new Label("⚠  Delete \"" + cred.getTitle() + "\"?");
            confirmMsg.setStyle("-fx-text-fill: #ff7a7a; -fx-font-size: 13px;");
            Button confirmYes = new Button("Yes, Delete");
            confirmYes.setStyle("-fx-background-color: linear-gradient(to right,#c0392b,#e74c3c);" +
                    "-fx-text-fill:white;-fx-font-weight:bold;-fx-padding:9px 18px;-fx-background-radius:6px;-fx-cursor:hand;");
            Button confirmNo = new Button("Cancel"); confirmNo.getStyleClass().add("secondary-btn");
            Region csp = new Region(); HBox.setHgrow(csp, Priority.ALWAYS);
            confirmRow.getChildren().addAll(confirmMsg, csp, confirmNo, confirmYes);

            deleteBtn.setOnAction(e -> { actionRow.setVisible(false); actionRow.setManaged(false); confirmRow.setVisible(true); confirmRow.setManaged(true); });
            confirmNo.setOnAction(e  -> { confirmRow.setVisible(false); confirmRow.setManaged(false); actionRow.setVisible(true); actionRow.setManaged(true); });
            confirmYes.setOnAction(e -> {
                vaultManager.removeCredential(cred);
                try { vaultManager.saveVault(); updateSidebarCount(); masterData.setAll(vaultManager.getCredentials()); } catch (Exception ex) { ex.printStackTrace(); }
                sidebarList.getSelectionModel().clearSelection();
                renderWelcome();
            });

            actionRow.getChildren().addAll(saveBtn, deleteBtn);
        } else {
            actionRow.getChildren().add(saveBtn);
        }

        saveBtn.setOnAction(e -> {
            String t = titleField.getText().trim(); if (t.isEmpty()) return;
            if (isNew) {
                vaultManager.addCredential(new Credential(t, userField.getText(), passField.getText(), urlField.getText(), notesArea.getText()));
            } else {
                String old = cred.getPassword();
                if (!passField.getText().equals(old)) cred.pushToHistory(old);
                cred.setTitle(t); cred.setUsername(userField.getText()); cred.setPassword(passField.getText());
                cred.setUrl(urlField.getText()); cred.setNotes(notesArea.getText());
            }
            try { vaultManager.saveVault(); masterData.setAll(vaultManager.getCredentials()); updateSidebarCount(); } catch (Exception ex) { ex.printStackTrace(); }
            if (isNew) { sidebarList.getSelectionModel().clearSelection(); renderWelcome(); }
            else { hSub.setText(urlField.getText().isEmpty() ? userField.getText() : urlField.getText()); }
        });

        // Assemble form
        form.getChildren().addAll(
            formSection("TITLE"), titleField,
            formSection("USERNAME"), userField,
            formSection("PASSWORD"), passRow, strengthRow, genPanel,
            histPanel != null ? histPanel : new Region(),
            formSection("URL"), urlField,
            formSection("NOTES"), notesArea,
            actionRow, confirmRow
        );

        detailContent.getChildren().addAll(header, form);
    }

    // ====================================================================
    // SECTION: INLINE WIDGETS
    // ====================================================================

    private VBox buildGeneratorInline(PasswordField target) {
        VBox panel = new VBox(10); panel.getStyleClass().add("inline-section");
        panel.setPadding(new Insets(14)); panel.setMaxWidth(Double.MAX_VALUE);

        Label lenLabel = new Label("Length: 16");
        lenLabel.setStyle("-fx-text-fill: #b46aff; -fx-font-weight: bold; -fx-font-size: 12px;");
        Slider slider = new Slider(8, 64, 16);
        slider.setMajorTickUnit(8); slider.setSnapToTicks(true); slider.setShowTickMarks(true);
        slider.valueProperty().addListener((o, ov, nv) -> lenLabel.setText("Length: " + nv.intValue()));

        CheckBox cbU = new CheckBox("A–Z"); cbU.setSelected(true);
        CheckBox cbL = new CheckBox("a–z"); cbL.setSelected(true);
        CheckBox cbD = new CheckBox("0–9"); cbD.setSelected(true);
        CheckBox cbS = new CheckBox("!@#"); cbS.setSelected(true);
        for (CheckBox cb : new CheckBox[]{cbU, cbL, cbD, cbS}) cb.setStyle("-fx-text-fill:#c8b8e8;-fx-font-size:12px;");
        HBox toggles = new HBox(14, cbU, cbL, cbD, cbS); toggles.setAlignment(Pos.CENTER_LEFT);

        TextField preview = new TextField(); preview.setEditable(false);
        preview.setStyle("-fx-font-family:monospace;-fx-font-size:13px;");

        Runnable refresh = () -> preview.setText(PasswordGenerator.generate(
                (int) slider.getValue(), cbU.isSelected(), cbL.isSelected(), cbD.isSelected(), cbS.isSelected()));
        refresh.run();
        slider.valueProperty().addListener((o, a, b) -> refresh.run());
        for (CheckBox cb : new CheckBox[]{cbU, cbL, cbD, cbS}) cb.selectedProperty().addListener((o, a, b) -> refresh.run());

        Button regenBtn = new Button("↻ Regenerate"); regenBtn.getStyleClass().add("ghost-btn");
        regenBtn.setOnAction(e -> refresh.run());
        Button useBtn = new Button("✅ Use This Password"); useBtn.getStyleClass().add("primary-btn");
        useBtn.setMaxWidth(Double.MAX_VALUE);
        useBtn.setOnAction(e -> target.setText(preview.getText()));

        panel.getChildren().addAll(lenLabel, slider, toggles, preview,
                new HBox(10, regenBtn), useBtn);
        return panel;
    }

    private VBox buildHistoryInline(Credential cred) {
        VBox panel = new VBox(0); panel.getStyleClass().add("inline-section");
        panel.setMaxWidth(Double.MAX_VALUE); panel.setPadding(new Insets(4, 0, 4, 0));

        List<String> history = cred.getPasswordHistory();
        for (int i = 0; i < history.size(); i++) {
            final String pw = history.get(i);
            HBox row = new HBox(10); row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(10, 14, 10, 14));
            row.setStyle("-fx-border-color: transparent transparent rgba(60,20,100,0.3) transparent; -fx-border-width:1px;");
            Label idx = new Label("#" + (i + 1)); idx.setStyle("-fx-text-fill:#5a4a7a;-fx-font-size:11px;-fx-min-width:20px;");
            Label pwLbl = new Label("••••••••"); pwLbl.setStyle("-fx-text-fill:#c8b8e8;-fx-font-family:monospace;-fx-font-size:13px;");
            Button show = new Button("Show"); show.getStyleClass().add("ghost-btn");
            show.setOnAction(e -> { if (pwLbl.getText().startsWith("•")) { pwLbl.setText(pw); show.setText("Hide"); } else { pwLbl.setText("••••••••"); show.setText("Show"); } });
            Button copy = new Button("📋"); copy.getStyleClass().add("ghost-btn");
            copy.setOnAction(e -> { ClipboardContent cc = new ClipboardContent(); cc.putString(pw); Clipboard.getSystemClipboard().setContent(cc); copy.setText("✔"); });
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            row.getChildren().addAll(idx, pwLbl, sp, show, copy);
            panel.getChildren().add(row);
        }
        return panel;
    }

    // ====================================================================
    // SECTION: UTILITIES
    // ====================================================================

    private void updateSidebarCount() {
        if (sidebarCount != null)
            sidebarCount.setText(vaultManager.getCredentials().size() + " credentials");
    }

    private Label formSection(String text) {
        Label l = new Label(text); l.getStyleClass().add("form-label"); return l;
    }

    private Label styledLabel(String text, String style) {
        Label l = new Label(text); l.setStyle(style); return l;
    }

    private String getCategoryIcon(String title) {
        if (title == null) return "🔑"; String t = title.toLowerCase();
        if (t.contains("bank") || t.contains("paypal") || t.contains("finance") || t.contains("credit")) return "🏦";
        if (t.contains("mail") || t.contains("gmail") || t.contains("outlook") || t.contains("yahoo")) return "📧";
        if (t.contains("github") || t.contains("gitlab") || t.contains("aws") || t.contains("dev") || t.contains("code")) return "💻";
        if (t.contains("instagram") || t.contains("facebook") || t.contains("twitter") || t.contains("tiktok") || t.contains("linkedin")) return "📱";
        if (t.contains("netflix") || t.contains("spotify") || t.contains("youtube") || t.contains("disney")) return "🎬";
        if (t.contains("vpn") || t.contains("ssh") || t.contains("admin") || t.contains("root")) return "🛡";
        if (t.contains("shop") || t.contains("amazon") || t.contains("ebay") || t.contains("store")) return "🛒";
        if (t.contains("game") || t.contains("steam") || t.contains("epic") || t.contains("xbox")) return "🎮";
        if (t.contains("google") || t.contains("apple") || t.contains("microsoft")) return "🌐";
        return "🔑";
    }

    private void autoClearCopy(Button btn, String text) {
        if (clipboardTimer != null) clipboardTimer.stop();
        ClipboardContent c = new ClipboardContent(); c.putString(text);
        Clipboard.getSystemClipboard().setContent(c);
        final int[] rem = {60}; btn.setText("✔ Copied (60s)");
        clipboardTimer = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            rem[0]--;
            if (rem[0] > 0) { btn.setText("✔ Copied (" + rem[0] + "s)"); }
            else { ClipboardContent e2 = new ClipboardContent(); e2.putString(""); Clipboard.getSystemClipboard().setContent(e2); btn.setText("📋"); clipboardTimer = null; }
        }));
        clipboardTimer.setCycleCount(60); clipboardTimer.play();
    }

    private Node[] buildStrengthMeter() {
        Pane fill = new Pane(); fill.getStyleClass().add("strength-fill"); fill.setPrefWidth(0);
        StackPane track = new StackPane(fill); StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        track.getStyleClass().add("strength-track"); track.setMaxWidth(Double.MAX_VALUE);
        Label label = new Label(); label.getStyleClass().add("strength-label");
        return new Node[]{track, fill, label};
    }

    private void updateStrengthMeter(String password, Pane fill, Label label) {
        if (password == null || password.isEmpty()) { fill.setPrefWidth(0); label.setText(""); return; }
        Strength s = PasswordStrengthAnalyzer.evaluate(password);
        Pane track = (Pane) fill.getParent();
        double w = track.getWidth() > 0 ? track.getWidth() : 360;
        fill.setPrefWidth(w * PasswordStrengthAnalyzer.fillRatio(s));
        track.widthProperty().addListener((obs, ov, nv) -> fill.setPrefWidth(nv.doubleValue() * PasswordStrengthAnalyzer.fillRatio(s)));
        fill.setStyle("-fx-background-color:" + s.color + ";-fx-background-radius:4px;");
        label.setText(s.label); label.setStyle("-fx-text-fill:" + s.color + ";-fx-font-size:11px;-fx-font-weight:bold;");
    }

    private HBox buildStatRow(String lbl, String val, String color) {
        HBox row = new HBox(); row.setAlignment(Pos.CENTER_LEFT); row.setPadding(new Insets(18, 28, 18, 28));
        row.setStyle("-fx-border-color:transparent transparent rgba(60,20,100,0.4) transparent;-fx-border-width:1px;");
        Label l = new Label(lbl); l.setStyle("-fx-font-size:14px;-fx-text-fill:#c8b8e8;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(val); v.setStyle("-fx-font-size:26px;-fx-font-weight:bold;-fx-text-fill:" + color + ";");
        row.getChildren().addAll(l, sp, v); return row;
    }

    // ====================================================================
    // SECTION: CSV IMPORT / EXPORT
    // ====================================================================

    private void importCsv() {
        FileChooser fc = new FileChooser(); fc.setTitle("Import CSV");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File file = fc.showOpenDialog(primaryStage); if (file == null) return;
        int imported = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String hdr = br.readLine(); if (hdr == null) return;
            String[] headers = hdr.split(",");
            int iN=-1,iU=-1,iP=-1,iUrl=-1,iNo=-1;
            for (int i = 0; i < headers.length; i++) {
                String h = headers[i].trim().toLowerCase().replace("\"","");
                if (h.equals("name")||h.equals("title")) iN=i;
                else if (h.equals("username")||h.equals("login_username")) iU=i;
                else if (h.equals("password")||h.equals("login_password")) iP=i;
                else if (h.equals("url")||h.equals("login_uri")) iUrl=i;
                else if (h.equals("note")||h.equals("notes")||h.equals("extra")) iNo=i;
            }
            if (iN<0||iU<0||iP<0) { showAlert("Import Error","Could not detect columns."); return; }
            String line;
            while ((line = br.readLine()) != null) {
                String[] cols = parseCsvLine(line);
                if (cols.length <= Math.max(iN, Math.max(iU, iP))) continue;
                String nm=cols[iN].trim(), us=cols[iU].trim(), pw=cols[iP].trim();
                String ur=(iUrl>=0&&iUrl<cols.length)?cols[iUrl].trim():"";
                String no=(iNo>=0&&iNo<cols.length)?cols[iNo].trim():"";
                if (!nm.isEmpty()) { vaultManager.addCredential(new Credential(nm,us,pw,ur,no)); imported++; }
            }
            vaultManager.saveVault(); masterData.setAll(vaultManager.getCredentials()); updateSidebarCount();
            showAlert("Import Complete", imported + " credential(s) imported.");
        } catch (Exception ex) { showAlert("Import Error", ex.getMessage()); }
    }

    private void exportCsv() {
        FileChooser fc = new FileChooser(); fc.setTitle("Export CSV");
        fc.setInitialFileName("thirdeye_export.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV","*.csv"));
        File file = fc.showSaveDialog(primaryStage); if (file == null) return;
        try (FileWriter fw = new FileWriter(file)) {
            fw.write("name,url,username,password,notes\n");
            for (Credential c : vaultManager.getCredentials())
                fw.write(csvEscape(c.getTitle())+","+csvEscape(c.getUrl())+","+csvEscape(c.getUsername())+","+csvEscape(c.getPassword())+","+csvEscape(c.getNotes())+"\n");
            showAlert("Export Complete", vaultManager.getCredentials().size() + " credential(s) exported.");
        } catch (Exception ex) { showAlert("Export Error", ex.getMessage()); }
    }

    private String[] parseCsvLine(String line) {
        List<String> res = new ArrayList<>(); StringBuilder cur = new StringBuilder(); boolean q = false;
        for (char c : line.toCharArray()) { if (c=='"') q=!q; else if (c==','&&!q) { res.add(cur.toString()); cur.setLength(0); } else cur.append(c); }
        res.add(cur.toString()); return res.toArray(new String[0]);
    }

    private String csvEscape(String s) {
        if (s==null) return "";
        return (s.contains(",")||s.contains("\"")||s.contains("\n")) ? "\""+s.replace("\"","\"\"")+"\"" : s;
    }

    private void showAlert(String title, String msg) {
        Stage a = new Stage(); a.setTitle(title); a.setResizable(false);
        VBox box = new VBox(16); box.setPadding(new Insets(28)); box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("vault-pane");
        Label l = new Label(msg); l.setStyle("-fx-text-fill:#e8deff;-fx-font-size:14px;"); l.setWrapText(true);
        Button ok = new Button("OK"); ok.getStyleClass().add("primary-btn"); ok.setOnAction(e -> a.close());
        box.getChildren().addAll(l, ok);
        Scene s = new Scene(box, 360, 170); s.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        a.setScene(s); a.show();
    }

    // ====================================================================
    // SECTION: UNDECORATED WINDOW WRAPPER
    // ====================================================================

    private Scene createUndecoratedScene(Region content, double width, double height) {
        VBox root = new VBox();
        root.getStyleClass().add("vault-pane");

        HBox titleBar = new HBox(0);
        titleBar.getStyleClass().add("custom-title-bar");
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setMinHeight(38);
        titleBar.setPrefHeight(38);
        titleBar.setMaxHeight(38);
        VBox.setVgrow(titleBar, Priority.NEVER);
        
        Label sysIcon = new Label("👁"); sysIcon.setStyle("-fx-text-fill: #b46aff; -fx-font-size: 14px;");
        Label sysTitle = new Label("Third Eye"); sysTitle.setStyle("-fx-text-fill: #e8deff; -fx-font-size: 12px; -fx-font-weight: bold;");
        
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        
        Button minBtn = new Button("—"); minBtn.getStyleClass().add("window-btn");
        minBtn.setMinHeight(38); minBtn.setPrefHeight(38); minBtn.setMaxHeight(38);
        minBtn.setOnAction(e -> primaryStage.setIconified(true));
        
        Button maxBtn = new Button("◻"); maxBtn.getStyleClass().add("window-btn");
        maxBtn.setMinHeight(38); maxBtn.setPrefHeight(38); maxBtn.setMaxHeight(38);
        maxBtn.setOnAction(e -> {
            boolean m = primaryStage.isMaximized();
            primaryStage.setMaximized(!m);
            maxBtn.setText(m ? "◻" : "❐");
        });
        
        Button closeBtn = new Button("✕"); closeBtn.getStyleClass().addAll("window-btn", "window-btn-close");
        closeBtn.setMinHeight(38); closeBtn.setPrefHeight(38); closeBtn.setMaxHeight(38);
        closeBtn.setOnAction(e -> {
            boolean minimizeToTray = prefs != null && prefs.getBoolean("minimizeToTray", true);
            if (minimizeToTray && java.awt.SystemTray.isSupported()) {
                primaryStage.hide();
            } else {
                Platform.exit();
                System.exit(0);
            }
        });

        // Padding around icon/title so drag area feels natural
        HBox.setMargin(sysIcon,  new Insets(0, 0, 0, 0));
        HBox.setMargin(sysTitle, new Insets(0, 8, 0, 6));

        titleBar.setFillHeight(true);
        titleBar.getChildren().addAll(sysIcon, sysTitle, spacer, minBtn, maxBtn, closeBtn);

        titleBar.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                boolean m = primaryStage.isMaximized();
                primaryStage.setMaximized(!m);
                maxBtn.setText(m ? "◻" : "❐");
            }
        });
        titleBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });
        titleBar.setOnMouseDragged(event -> {
            primaryStage.setX(event.getScreenX() - xOffset);
            primaryStage.setY(event.getScreenY() - yOffset);
        });

        VBox.setVgrow(content, Priority.ALWAYS);
        root.getChildren().addAll(titleBar, content);

        Scene scene = new Scene(root, width, height);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        if (prefs != null && prefs.getBoolean("lightMode", false)) {
            java.net.URL lightCss = getClass().getResource("/light-styles.css");
            if (lightCss != null) scene.getStylesheets().add(lightCss.toExternalForm());
        }
        return scene;
    }

    public static void main(String[] args) { launch(args); }
}
