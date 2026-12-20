package essentials.tpa;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The pending teleport requests, only in memory. Whoever makes one also decides when it expires. */
public final class TpaService {

    /** A new object for every request, so that the expiry of an old one never removes a newer one. */
    public static final class Request {
        private final UUID sender;
        private final UUID target;

        private Request(UUID sender, UUID target) {
            this.sender = sender;
            this.target = target;
        }

        public UUID sender() {
            return this.sender;
        }
    }

    /** By who receives, then by who sent, oldest first. */
    private final Map<UUID, LinkedHashMap<UUID, Request>> requests = new HashMap<>();

    /** @return the new request, or {@code null} when this one is already waiting */
    public synchronized Request add(UUID sender, UUID target) {
        LinkedHashMap<UUID, Request> waiting = this.requests.computeIfAbsent(target, id -> new LinkedHashMap<>());
        if (waiting.containsKey(sender)) {
            return null;
        }
        Request request = new Request(sender, target);
        waiting.put(sender, request);
        return request;
    }

    /** @return false when it was already answered or removed */
    public synchronized boolean remove(Request request) {
        Map<UUID, Request> waiting = this.requests.get(request.target);
        return waiting != null && waiting.remove(request.sender, request);
    }

    /** @return who is waiting for an answer of this player, oldest first */
    public synchronized List<UUID> senders(UUID target) {
        LinkedHashMap<UUID, Request> waiting = this.requests.get(target);
        return waiting == null ? List.of() : List.copyOf(waiting.keySet());
    }

    /** Removes and returns the request of {@code sender}, or {@code null}. */
    public synchronized Request take(UUID target, UUID sender) {
        LinkedHashMap<UUID, Request> waiting = this.requests.get(target);
        return waiting == null ? null : waiting.remove(sender);
    }

    /** Forgets everything sent or received by a player who left. */
    public synchronized void forget(UUID player) {
        this.requests.remove(player);
        this.requests.values().forEach(waiting -> waiting.remove(player));
    }
}
