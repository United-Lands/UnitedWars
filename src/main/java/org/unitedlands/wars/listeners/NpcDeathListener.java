package org.unitedlands.wars.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.WarNpc;
import org.unitedlands.wars.classes.war.WarScoreType;
import org.unitedlands.wars.events.WarScoreEvent;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class NpcDeathListener implements Listener {

    @EventHandler
    public void onNpcDeath(EntityDeathEvent event) {

        if (!WarRegistry.instance().anyWarsActive())
            return;

        var entity = event.getEntity();
        if (UnitedWarsConfig.get().worldBlacklist().contains(entity.getWorld().getName()))
            return;

        var npc = WarNpc.of(entity);
        if (npc == null)
            return;

        var war = npc.war();

        if (!(entity.getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent))
            return;
        if (!(PlayerDeathListener.findKillingEntity(entity, damageEvent) instanceof Player killer))
            return;

        var killerFaction = war.getPlayerFaction(killer);
        if (killerFaction == null || killerFaction.equals(npc.faction()))
            return;

        var killerCitizen = UnitedLandsDataManager.instance().getCitizen(killer);
        if (killerCitizen == null)
            return;

        var killerRank = MilitaryRankManager.instance().getMilitaryRank(killerCitizen);
        if (killerRank.equals(MilitaryRankManager.DEFAULT_RANK))
            return;

        if (WarMetaDataManager.instance().getWarLives(killer, war) <= 0)
            return;

        var reward = PlayerDeathListener.calculateKillReward(killerRank, npc.rank());
        if (reward == null)
            return;

        new WarScoreEvent(war, killer, killerFaction, WarScoreType.PLAYER_KILLED_NPC, reward).callEvent();
    }
}
