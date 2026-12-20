package essentials.warp;

/**
 * One file of the "warps" folder.
 *
 * @param name       the file name without ".yml"
 * @param permission needed to use it; empty means everyone
 * @param location   {@code world;x;y;z;yaw;pitch}
 * @param sound      played on arrival, or "NONE"
 * @param particle   shown on arrival, or "NONE"
 * @param delay      seconds of waiting before the teleport
 */
public record Warp(String name, String permission, String chat, String title, String actionbar,
        String location, String sound, String particle, int delay) {

    public Warp at(String value) {
        return new Warp(this.name, this.permission, this.chat, this.title, this.actionbar,
                value, this.sound, this.particle, this.delay);
    }
}
