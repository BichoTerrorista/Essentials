package essentials.announcement;

import essentials.announcement.AnnouncementSettings.Announcement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Whose turn it is. An announcement only comes back after all the others, and never twice in a row.
 * Goes by the names, so a reload carries on from where it was.
 */
final class AnnouncementQueue {

    private final RandomGenerator dice;
    /** Those that already appeared in this round. */
    private final Set<String> shown = new HashSet<>();
    private String last;

    AnnouncementQueue(RandomGenerator dice) {
        this.dice = dice;
    }

    /** @param all in order, never empty */
    Announcement next(List<Announcement> all, boolean random) {
        List<Announcement> waiting = all.stream().filter(one -> !this.shown.contains(one.id())).toList();
        if (waiting.isEmpty()) {
            this.shown.clear();
            // The last of a round may not open the next one, unless it is the only one there is.
            waiting = all.size() == 1 ? all : all.stream().filter(one -> !one.id().equals(this.last)).toList();
        }
        Announcement next = waiting.get(random ? this.dice.nextInt(waiting.size()) : 0);
        this.shown.add(next.id());
        this.last = next.id();
        return next;
    }
}
