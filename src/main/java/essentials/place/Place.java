package essentials.place;

/** The places an admin sets by standing on them. */
public enum Place {

    SPAWN("spawn"),
    VIP_SPAWN("spawn-vip"),
    SHOP("loja"),
    VIP_SHOP("loja-vip");

    private final String key;

    Place(String key) {
        this.key = key;
    }

    /** Section of the file of the places. */
    String key() {
        return this.key;
    }
}
