package essentials.compat.modern;

import essentials.compat.Compat;
import org.bukkit.GameRules;
import org.bukkit.World;

public final class RulesModern implements Compat.Rules {

    @Override
    public void apply(World world, boolean immediateRespawn, boolean advanceTime) {
        world.setGameRule(GameRules.IMMEDIATE_RESPAWN, immediateRespawn);
        world.setGameRule(GameRules.ADVANCE_TIME, advanceTime);
    }
}