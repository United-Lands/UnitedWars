package org.unitedlands.wars.listeners;

import java.util.UUID;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.WarScoreType;
import org.unitedlands.wars.events.WarScoreEvent;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class NpcDeathListener implements Listener {

    @EventHandler
    public void onNpcDeath(EntityDeathEvent event) {

        if (!WarManager.instance().anyWarsActive())
            return;

        var npc = event.getEntity();
        if (npc instanceof Player)
            return;

        var pdc = npc.getPersistentDataContainer();
        if (!pdc.getOrDefault(key("npc"), PersistentDataType.BOOLEAN, false))
            return;

        var warId = readUuid(pdc, "war");
        var npcFactionId = readUuid(pdc, "faction");
        var npcRank = pdc.get(key("rank"), PersistentDataType.STRING);
        if (warId == null || npcFactionId == null || npcRank == null)
            return;

        if (UnitedWarsConfig.get().worldBlacklist().contains(npc.getWorld().getName()))
            return;

        var war = WarManager.instance().getWar(warId);
        if (war == null || !Boolean.TRUE.equals(war.isActive()))
            return;

        var npcFaction = WarManager.instance().getWarFaction(npcFactionId);
        if (npcFaction == null)
            return;

        if (!(npc.getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent))
            return;
        if (!(PlayerDeathListener.findKillingEntity(npc, damageEvent) instanceof Player killer))
            return;

        var killerFaction = war.getPlayerFaction(killer);
        if (killerFaction == null || killerFaction.equals(npcFaction))
            return;

        var killerCitizen = UnitedLandsDataManager.instance().getCitizen(killer);
        if (killerCitizen == null)
            return;

        var killerRank = WarManager.instance().getCitizenMilitaryRank(killerCitizen);
        if (killerRank.equals(WarManager.DEFAULT_MILITARY_RANK))
            return;

        if (WarMetaDataManager.instance().getWarLives(killer, war) <= 0)
            return;

        var reward = PlayerDeathListener.calculateKillReward(killerRank, npcRank);
        if (reward == null)
            return;

        new WarScoreEvent(war, killer, killerFaction, WarScoreType.PLAYER_KILLED_NPC, reward).callEvent();
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(UnitedWars.instance(), name);
    }

    private UUID readUuid(PersistentDataContainer pdc, String name) {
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
