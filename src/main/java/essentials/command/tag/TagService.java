package essentials.command.tag;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;

/**
 * Talks to LuckPerms only through its API: no "lp" command is ever run, so nothing shows up in chat
 * or in the console. Every call that touches storage returns a future and never blocks the caller.
 * Only loaded when LuckPerms is installed.
 */
final class TagService {

    private final LuckPerms api;

    TagService(LuckPerms api) {
        this.api = api;
    }

    /** All groups LuckPerms has loaded (it loads every group at startup), heaviest first. Memory only. */
    List<Group> groups() {
        return this.api.getGroupManager().getLoadedGroups().stream()
                .sorted(Comparator.<Group>comparingInt(group -> group.getWeight().orElse(0)).reversed()
                        .thenComparing(Group::getName))
                .toList();
    }

    Group group(String name) {
        return this.api.getGroupManager().getGroup(name.toLowerCase(Locale.ROOT));
    }

    static String displayName(Group group) {
        String display = group.getDisplayName();
        return display == null || display.isBlank() ? group.getName() : display;
    }

    /** Online or offline, as long as LuckPerms knows the name. Completes with null when it does not. */
    CompletableFuture<UUID> lookup(String name) {
        return this.api.getUserManager().lookupUniqueId(name);
    }

    /** Names of the groups the player is in. */
    CompletableFuture<Set<String>> currentGroups(UUID id) {
        return this.api.getUserManager().loadUser(id).thenApply(user -> user.getNodes(NodeType.INHERITANCE).stream()
                .map(InheritanceNode::getGroupName)
                .collect(Collectors.toUnmodifiableSet()));
    }

    /**
     * Makes {@code group} the player's only group: loads, changes, saves and then tells the other servers
     * to reload the player, so the change shows up without a relog. The push only happens when a
     * LuckPerms messaging service is configured.
     */
    CompletableFuture<Void> setGroup(UUID id, String group) {
        return this.api.getUserManager().loadUser(id).thenCompose(user -> {
            user.data().clear(NodeType.INHERITANCE::matches);
            user.data().add(InheritanceNode.builder(group).build());
            return this.api.getUserManager().saveUser(user)
                    .thenRun(() -> this.api.getMessagingService().ifPresent(service -> service.pushUserUpdate(user)));
        });
    }
}