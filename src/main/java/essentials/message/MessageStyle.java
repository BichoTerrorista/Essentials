package essentials.message;

/** What every set of messages shares: the external placeholders. */
public record MessageStyle(PlaceholderResolver placeholders) {
}
