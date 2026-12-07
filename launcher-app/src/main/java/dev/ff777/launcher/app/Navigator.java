package dev.ff777.launcher.app;

/** What pages may ask the main window to do. */
public interface Navigator {
    String HOME = "home";
    String INSTANCES = "instances";
    String LOGS = "logs";
    String SETTINGS = "settings";

    void show(String page);

    /** Opens the "new instance" dialog. */
    void newInstance();

    /** Opens the Microsoft sign-in dialog. */
    void signIn();
}
