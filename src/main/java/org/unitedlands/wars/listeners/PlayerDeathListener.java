package org.unitedlands.wars.listeners;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Trident;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarScoreType;
import org.unitedlands.wars.events.WarLivesUpdateEvent;
import org.unitedlands.wars.events.WarScoreEvent;
import org.unitedlands.wars.managers.PlayerWarStatsManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.wars.managers.PlayerWarStatsManager.WarStatType;

@UnitedListener
public class PlayerDeathListener implements Listener {

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {

        if (!WarManager.instance().anyWarsActive())
            return;

        var victim = event.getEntity();
        List<String> worldBlacklist = UnitedWarsConfig.get().worldBlacklist();
        String world = victim.getLocation().getWorld().getName();
        if (worldBlacklist.contains(world)) {
            return;
        }

        // Check if the victim is in a war
        var victimWars = WarManager.instance().getActivePlayerWars(victim);
        if (victimWars == null || victimWars.isEmpty()) {
            return;
        }

        // Check if this is a death caused by an entity
        EntityDamageEvent damageEvent = victim.getLastDamageCause();
        if (!(damageEvent instanceof EntityDamageByEntityEvent))
            return;

        War sharedWar = null;

        boolean isNPCKill = false;
        String killerRank = "default";
        WarFaction killerFaction = null;
        Integer killerWarLives = 0;

        LivingEntity killer = findKillingEntity(victim, (EntityDamageByEntityEvent) damageEvent);
        Player killingPlayer = null;

        if (killer == null) {
            // There's no killer. Cancel.
            return;
        } else {
            if (killer instanceof Player playerKiller) {

                // If killer is a player, get the first war they share with the victim.
                // If they don't share any, cancel.
                for (var victimWar : victimWars) {
                    if (victimWar.isPlayerInWar(playerKiller)) {
                        sharedWar = victimWar;
                        break;
                    }
                }
                if (sharedWar == null)
                    return;

                killingPlayer = playerKiller;

                // Populate the killer data based on the shared war
                var killerCitizen = UnitedLandsDataManager.instance().getCitizen(playerKiller);
                if (killerCitizen == null)
                    return;
                killerRank = WarManager.instance().getCitizenMilitaryRank(killerCitizen);
                killerFaction = sharedWar.getPlayerFaction(playerKiller);
                killerWarLives = WarMetaDataManager.instance().getWarLives(playerKiller, sharedWar);

            } else {

                // If the killer is an NPC, see if it shares its war with the victim. If so,
                // populate the killer data, otherwise cancel.
                var pdc = killer.getPersistentDataContainer();
                // Regular mobs carry no NPC tag, so default to false instead of unboxing null
                if (!pdc.getOrDefault(new NamespacedKey(UnitedWars.instance(), "npc"), PersistentDataType.BOOLEAN, false)) {
                    return;
                }

                var warId = pdc.get(new NamespacedKey(UnitedWars.instance(), "war"), PersistentDataType.STRING);
                var factionId = pdc.get(new NamespacedKey(UnitedWars.instance(), "faction"), PersistentDataType.STRING);
                var rank = pdc.get(new NamespacedKey(UnitedWars.instance(), "rank"), PersistentDataType.STRING);
                if (warId == null || factionId == null || rank == null)
                    return;

                var npcWar = WarManager.instance().getWar(UUID.fromString(warId));
                if (npcWar == null)
                    return;

                for (var victimWar : victimWars) {
                    if (victimWar.equals(npcWar)) {
                        sharedWar = victimWar;
                        break;
                    }
                }
                if (sharedWar == null)
                    return;

                killerFaction = WarManager.instance().getWarFaction(UUID.fromString(factionId));
                if (killerFaction == null)
                    return;

                killerRank = rank;
                killerWarLives = 1;
                isNPCKill = true;
            }
        }

        var victimFaction = sharedWar.getPlayerFaction(victim);
        if (victimFaction == null || victimFaction.equals(killerFaction))
            return;

        // If the players are not tracked by UnitedLands, don't continue
        var victimCitizen = UnitedLandsDataManager.instance().getCitizen(victim);
        if (victimCitizen == null)
            return;

        // Get the victim's and killer's military rank
        String victimMilitaryRank = WarManager.instance().getCitizenMilitaryRank(victimCitizen);

        // Skip if the killer is a civilian
        if (victimMilitaryRank.equals("default") || killerRank.equals("default")) {
            return;
        }

        boolean isVictimLeader = false;
        // if (victimRes.isMayor() || victimRes.isKing()) {
        if (victimCitizen.isMayor() || victimCitizen.isLeader()) {
            isVictimLeader = true;
        }

        // Update the victim's death stats regardless of war lives
        if (isNPCKill) {
            PlayerWarStatsManager.instance().updatePlayerStats(Map.of(WarStatType.NPC_DEATH, 1), victim);
        } else {
            PlayerWarStatsManager.instance().updatePlayerStats(Map.of(WarStatType.PLAYER_DEATH, 1), victim);
        }

        var killReward = calculateKillReward(killerRank, victimMilitaryRank);
        if (killReward == null)
            return;

        Double leaderBonusMultiplier = UnitedWarsConfig.get().scoreSettings().pvpKills().leaderKillMultiplier();

        // If either player is out of lives, continue
        var victimWarLives = WarMetaDataManager.instance().getWarLives(victim, sharedWar);

        if (victimWarLives <= 0 || killerWarLives <= 0)
            return;

        // Adjust score based on ranks and bonuses

        WarScoreType scoreType;
        int adjustedReward = killReward;

        if (isNPCKill) {
            scoreType = WarScoreType.NPC_KILLED_PLAYER;
        } else {
            scoreType = WarScoreType.PVP_KILL;
            if (isVictimLeader) {
                scoreType = WarScoreType.PVP_KILL_LEADER;
                adjustedReward = (int) Math.round((double) adjustedReward * leaderBonusMultiplier);
            }
        }

        // Call the score event for the killer
        WarScoreEvent scoreEvent = new WarScoreEvent(sharedWar, killingPlayer, killerFaction, scoreType, adjustedReward);
        scoreEvent.callEvent();

        // Deduct war lives for the victim
        var newVictimLives = Math.max(0, victimWarLives - 1);
        var war = sharedWar;

        Bukkit.getScheduler().runTask(UnitedWars.instance(), () -> deductWarLife(war, victim, victimFaction, victimWarLives, newVictimLives));
    }

    private void deductWarLife(War war, Player victim, WarFaction victimFaction, int oldLives, int newLives) {

        if (WarManager.instance().getWar(war.getUuid()) == null)
            return;

        WarLivesUpdateEvent warLivesUpdateEvent = new WarLivesUpdateEvent(war, victim, victimFaction, oldLives, newLives);
        warLivesUpdateEvent.callEvent();

        if (warLivesUpdateEvent.isCancelled())
            return;

        WarMetaDataManager.instance().setWarLives(victim, war, warLivesUpdateEvent.getNewLives());

        if (warLivesUpdateEvent.getNewLives() <= 0) {
            // This death eliminated them.
            United.messenger().send(victim, "player.war.war-lives.final", war.getCleanTitle());
        } else {
            // Lives still remaining.
            United.messenger().send(victim, "player.war.war-lives.lost", String.valueOf(warLivesUpdateEvent.getNewLives()), war.getCleanTitle());
        }
    }

    public static Integer calculateKillReward(String killerRank, String victimRank) {
        var killerRankSettings = UnitedWarsConfig.get().militaryRanks().get(killerRank);
        if (killerRankSettings == null) {
            United.logger().warning("Unknown military rank '" + killerRank + "' of killer, no kill score awarded.", "UnitedWars");
            return null;
        }
        var victimRankScore = UnitedWarsConfig.get().scoreSettings().pvpKills().rankScores().get(victimRank);
        if (victimRankScore == null) {
            United.logger().warning("No kill score configured for military rank '" + victimRank + "', no kill score awarded.", "UnitedWars");
            return null;
        }
        return (int) Math.round((double) victimRankScore.val() * killerRankSettings.scoreMultiplier());
    }

    public static LivingEntity findKillingEntity(LivingEntity deceased, EntityDamageByEntityEvent damageEvent) {

        Entity damager = damageEvent.getDamager();
        LivingEntity killer = null;

        // Direct kill
        if (damager instanceof LivingEntity) {
            killer = (LivingEntity) damager;
        }

        // Projectile shot by player
        else if (damager instanceof Projectile projectile) {
            if (projectile.getShooter() instanceof LivingEntity) {
                killer = (LivingEntity) projectile.getShooter();
            }
        }

        // Trident
        else if (damager instanceof Trident trident) {
            if (trident.getShooter() instanceof LivingEntity) {
                killer = (LivingEntity) trident.getShooter();
            }
        }

        // TNT
        else if (damager instanceof TNTPrimed tnt) {
            if (tnt.getSource() instanceof LivingEntity) {
                killer = (LivingEntity) tnt.getSource();
            }
        }

        // Thrown potion
        else if (damager instanceof ThrownPotion potion) {
            if (potion.getShooter() instanceof LivingEntity) {
                killer = (LivingEntity) potion.getShooter();
            }
        }

        // Wolf tamed by player
        else if (damager instanceof Wolf wolf) {
            if (wolf.isTamed() && wolf.getOwner() instanceof LivingEntity) {
                killer = (LivingEntity) wolf.getOwner();
            }
        }

        return killer;
    }

}
