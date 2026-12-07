package dev.ff777.launcher.auth;

/** Service addresses; tests point these at a local server. */
public record Endpoints(String microsoftAuthority, String xboxUser, String xsts, String minecraft) {

    public static Endpoints official(AuthConfig config) {
        return new Endpoints(config.authority(),
                "https://user.auth.xboxlive.com",
                "https://xsts.auth.xboxlive.com",
                "https://api.minecraftservices.com");
    }
}
