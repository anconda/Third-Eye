package com.thirdeye.ui;

/**
 * Launcher class to bypass JavaFX 11+ module path requirements.
 * Because this class does NOT extend javafx.application.Application,
 * the JVM will allow JavaFX to load naturally from the standard classpath.
 */
public class App {
    public static void main(String[] args) {
        MainApp.main(args);
    }
}
