package com.sk89q.worldedit.bukkit;

import com.sk89q.worldedit.util.Location;

public final class BukkitAdapter {

    private BukkitAdapter() {
    }

    public static Location adapt(org.bukkit.Location location) {
        return new Location();
    }
}
