package essentials.lobby;

/** What the server and the proxy say to each other. Used by both sides, so no platform classes here. */
public final class LobbyChannel {

    public static final String NAMESPACE = "essentials";
    public static final String NAME = "lobby";
    public static final String ID = NAMESPACE + ":" + NAME;

    /** Answers of the proxy when the player stays where they are. */
    public static final String ALREADY_THERE = "ja-no-lobby";
    public static final String FULL = "cheio";

    private LobbyChannel() {
    }
}
