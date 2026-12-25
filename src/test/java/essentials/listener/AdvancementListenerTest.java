package essentials.listener;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import essentials.Essentials;
import io.papermc.paper.advancement.AdvancementDisplay;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class AdvancementListenerTest {

    private ServerMock server;
    private Essentials plugin;

    @BeforeEach
    void setUp() {
        this.server = MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static <T> T fake(Class<T> type, Object display) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (self, method, arguments) -> method.getName().equals("getDisplay") ? display : null));
    }

    /** @return whether the player was kept from earning it */
    private boolean blocked(boolean visible) {
        Advancement advancement = fake(Advancement.class, visible ? fake(AdvancementDisplay.class, null) : null);
        // MockBukkit has no advancement progress, which the event asks for.
        PlayerMock player = new PlayerMock(this.server, "Steve") {
            @Override
            public AdvancementProgress getAdvancementProgress(Advancement of) {
                return fake(AdvancementProgress.class, null);
            }
        };
        var event = new PlayerAdvancementCriterionGrantEvent(player, advancement, "test");
        new AdvancementListener(this.plugin::settings).onProgress(event);
        return event.isCancelled();
    }

    @Test
    void advancementsAreBlockedButRecipesAreNot() {
        assertTrue(blocked(true));
        assertFalse(blocked(false));
    }

    @Test
    void theOptionTurnsThemBackOn() throws Exception {
        File config = new File(this.plugin.getDataFolder(), "config.yml");
        String text = Files.readString(config.toPath());
        assertTrue(text.contains("desativar-conquistas: true"));
        Files.writeString(config.toPath(), text.replace("desativar-conquistas: true", "desativar-conquistas: false"));
        assertTrue(this.plugin.reload());
        assertFalse(blocked(true));
    }
}
