package dev.ff777.launcher.app;

/** What pages may ask the main window to do. */
public interface Navigator {
    String HOME = "home";
    String INSTANCES = "instances";
    String SERVERS = "servers";
    String CONTENT = "content";
    String SCREENSHOTS = "screenshots";
    String LOGS = "logs";
    String STATS = "stats";
    String SETTINGS = "settings";

    void show(String page);

    /** Opens the "new instance" dialog. */
    void newInstance();

    /** Opens the Microsoft sign-in dialog. */
    void signIn();

    /** Opens the performance preset dialog for an instance. */
    void presets(dev.ff777.launcher.instance.Instance instance);
}
