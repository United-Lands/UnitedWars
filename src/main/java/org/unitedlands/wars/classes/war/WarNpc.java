package org.unitedlands.wars.classes.war;

import java.util.UUID;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.managers.WarRegistry;

public record WarNpc(War war, WarFaction faction, String rank) {

    public static void tag(Entity entity, WarFaction faction, String rank) {
        var pdc = entity.getPersistentDataContainer();
        pdc.set(key("npc"), PersistentDataType.BOOLEAN, true);
        pdc.set(key("rank"), PersistentDataType.STRING, rank);
        pdc.set(key("faction"), PersistentDataType.STRING, faction.getUuid().toString());
        pdc.set(key("war"), PersistentDataType.STRING, faction.getWar().getUuid().toString());
    }

    public static WarNpc of(Entity entity) {

        if (entity == null || entity instanceof Player)
            return null;

        var pdc = entity.getPersistentDataContainer();
        if (!pdc.getOrDefault(key("npc"), PersistentDataType.BOOLEAN, false))
            return null;

        var warId = readUuid(pdc, "war");
        var factionId = readUuid(pdc, "faction");
        var rank = pdc.get(key("rank"), PersistentDataType.STRING);
        if (warId == null || factionId == null || rank == null)
            return null;

        var war = WarRegistry.instance().getWar(warId);
        if (war == null || !Boolean.TRUE.equals(war.isActive()))
            return null;

        var faction = WarRegistry.instance().getWarFaction(factionId);
        if (faction == null)
            return null;

        return new WarNpc(war, faction, rank);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(UnitedWars.instance(), name);
    }

    private static UUID readUuid(PersistentDataContainer pdc, String name) {
        var value = pdc.get(key(name), PersistentDataType.STRING);
        if (value == null)
            return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
