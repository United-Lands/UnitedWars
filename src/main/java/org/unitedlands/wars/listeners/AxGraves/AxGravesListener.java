package org.unitedlands.wars.listeners.AxGraves;

import java.util.List;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.classes.warzone.WarZoneSettlement;
import org.unitedlands.wars.listeners.PlayerDeathListener;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import com.artillexstudios.axgraves.api.events.GravePreSpawnEvent;
import org.bukkit.event.EventPriority;
import org.unitedlands.unitedlands.managers.PlayerCacheManager;

@UnitedListener(requirePlugins = "AxGraves")
public class AxGravesListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH)
    public void onGraveSpawnPrepare(GravePreSpawnEvent event) {

        if (!WarRegistry.instance().anyWarsActive())
            return;

        if (!UnitedWarsConfig.get().warGraves().enableWarGraveControl())
            return;

        Player victim = event.getPlayer();

        List<String> worldBlacklist = UnitedWarsConfig.get().worldBlacklist();
        String world = victim.getLocation().getWorld().getName();
        if (worldBlacklist.contains(world)) {
            return;
        }

        var damageEvent = victim.getLastDamageCause();
        if (!(damageEvent instanceof EntityDamageByEntityEvent damageByEntity))
            return;

        LivingEntity killingEntity = PlayerDeathListener.findKillingEntity(victim, damageByEntity);
        if (killingEntity == null) {
            United.logger().info(String.format("[GraveManager] %s died during a war, but no killer was found. Creating grave.", victim.getName()));
            return;
        }

        // Any kill by a non-player reverts to the default grave handling.
        if (!(killingEntity instanceof Player killer)) {
            return;
        }

        var victimWars = WarRegistry.instance().getActivePlayerWars(victim);
        var killerWars = WarRegistry.instance().getActivePlayerWars(killer);

        boolean punishThirdParty = UnitedWarsConfig.get().warGraves().punishThirdPartyInterference();
        boolean victimInWar = (victimWars != null) && !victimWars.isEmpty();
        boolean killerInWar = (killerWars != null) && !killerWars.isEmpty();

        // If a third party kills a war participant, force grave creation.
        if (punishThirdParty && victimInWar && !killerInWar) {
            United.logger().info(String.format("[GraveManager] %s (neutral) killed %s (war participant). Creating grave.", killer.getName(), victim.getName()));
            forceGrave(event);
            return;
        }

        var victimDeathCoordinates = CoordinateUtils.locationToChunkCoordinates(victim.getLocation());

        // If a war participant kills a third party, potentially force items to floor.
        if (punishThirdParty && !victimInWar && killerInWar) {

            // Determine if death location is a warzone.
            if (WarRegistry.instance().isChunkInWarZone(victimDeathCoordinates)) {

                WarZone warZone = WarRegistry.instance().getWarZone(victimDeathCoordinates);

                // Civilian protection: war zone is a WarZoneSettlement and the victim is a
                // civilian citizen of that resident.
                if (warZone instanceof WarZoneSettlement) {

                    var victimCititzen = UnitedLandsDataManager.instance().getCitizen(victim);
                    if (victimCititzen == null) {
                        United.logger().warning("[GraveManager] Could not find victim citizen data. Creating grave.");
                        return;
                    }

                    var settlement = UnitedLandsDataManager.instance().getSettlement(warZone.getGeopolObjectId());
                    if (settlement == null) {
                        United.logger().warning("[GraveManager] Could not find settlement for WarZoneSettlement. Creating grave.");
                        return;
                    }

                    boolean victimIsCivilianOfWarzoneTown = victimCititzen.hasSettlement() && victimCititzen.getSettlement().equals(settlement);

                    if (victimIsCivilianOfWarzoneTown) {
                        // Civilian is in their own town, create grave.
                        United.logger().info(String.format("[GraveManager] %s (civilian of %s) was killed by %s in their own town. Creating grave.",
                                victim.getName(), settlement.getName(), killer.getName()));
                        forceGrave(event);
                        return;
                    }

                }

                // True outsider standing in warzone, not a resident.
                United.logger().info(String.format("[GraveManager] %s (neutral outsider) was killed by %s (war participant) in a warzone. Dropping items.",
                        victim.getName(), killer.getName()));
                event.setCancelled(true);
                return;

            }

        }

        // All cases of the victim or killer not being in a war are covered, only
        // continue for war particpants. The only other case is two non-participating players, 
        // which can be handled by the server defaults.
        if (victimWars == null || victimWars.isEmpty() || killerWars == null || killerWars.isEmpty())
            return;

        for (var victimWar : victimWars) {

            boolean killerInSameWar = victimWar.isPlayerInWar(killer);
            if (!killerInSameWar)
                continue;

            var victimFaction = victimWar.getPlayerFaction(victim);
            if (victimFaction == null) {
                United.logger().warning("[GraveManager] No victim faction in victim war. Skipping.");
                continue;
            }

            int victimWarLives = WarMetaDataManager.instance().getWarLives(victim, victimWar);
            if (victimWarLives <= 0) {
                var killerFaction = victimWar.getPlayerFaction(killer);
                if (killerFaction != null && !killerFaction.equals(victimFaction) && isPvpOrWarZone(victim.getLocation())) {
                    United.logger().info(String.format("[GraveManager] %s has 0 war lives in war '%s' and was killed by enemy %s in a PvP or war zone. Dropping items.",
                            victim.getName(), victimWar.getTitle(), killer.getName()));
                    event.setCancelled(true);
                    return;
                }
                United.logger().info(
                        String.format("[GraveManager] %s has 0 war lives in war '%s'. Skipping grave behaviour.", victim.getName(), victimWar.getTitle()));
                return;
            }

            var killerWarLives = WarMetaDataManager.instance().getWarLives(killer, victimWar);
            if (killerWarLives <= 0) {
                United.logger().info(String.format("[GraveManager] %s (killer) has 0 war lives in war '%s'. Skipping grave behaviour.", killer.getName(),
                        victimWar.getTitle()));
                return;
            }

            var warZone = victimWar.getWarZoneForChunk(victimDeathCoordinates);
            boolean inWarZone = warZone != null;
            boolean inFriendlyZone = inWarZone && victimFaction.getUuid().equals(warZone.getOccupierId());
            boolean inHostileZone = inWarZone && !(victimFaction.getUuid().equals(warZone.getOccupierId()));

            if (inFriendlyZone) {
                if (UnitedWarsConfig.get().warGraves().gravesInFriendlyLand()) {
                    United.logger().info(String.format("[GraveManager] %s killed %s in a friendly war zone in war '%s. Creating grave.", killer.getName(),
                            victim.getName(), victimWar.getTitle()));
                    forceGrave(event);
                } else {
                    United.logger().info(String.format("[GraveManager] %s killed %s in friendly land in war '%s'. Dropping items.", killer.getName(),
                            victim.getName(), victimWar.getTitle()));
                    event.setCancelled(true);
                }
                return;
            } 
            
            if (inHostileZone) {
                if (!UnitedWarsConfig.get().warGraves().gravesInHostileLand()) {
                    United.logger().info(String.format("[GraveManager] %s killed %s in a hostile zone in war '%s'. Dropping items.", killer.getName(),
                            victim.getName(), victimWar.getTitle()));
                    event.setCancelled(true);
                    return;
                }
            } 
            
            if (!inWarZone) {
                if (!UnitedWarsConfig.get().warGraves().gravesInWildLand()) {
                    United.logger().info(String.format("[GraveManager] %s was killed by %s in wild land in war '%s'. Dropping items.", victim.getName(),
                            killer.getName(), victimWar.getTitle()));
                    event.setCancelled(true);
                    return;
                }
            } 
            
            United.logger().info(String.format("[GraveManager] %s was killed by %s in war '%s'. Creating grave.", victim.getName(), killer.getName(),
                    victimWar.getTitle()));
            forceGrave(event);
            return;

        }

        United.logger().info(String.format("[GraveManager] %s died during war, killed by %s. They don't share any wars. Creating grave.",
                victim.getName(), killer.getName()));

    }

    private boolean isPvpOrWarZone(Location location) {
        if (WarRegistry.instance().isChunkInWarZone(CoordinateUtils.locationToChunkCoordinates(location)))
            return true;

        var settlementChunk = UnitedLandsDataManager.instance().getSettlementChunk(CoordinateUtils.locationToChunkCoordinates(location));
        if (settlementChunk != null)
            return settlementChunk.allowPvp();

        var region = UnitedLandsDataManager.instance().getRegion(CoordinateUtils.locationToChunkCenterCoordinates(location));
        return region == null || region.allowPvp();
    }

    private void forceGrave(GravePreSpawnEvent event) {
        if (PlayerCacheManager.instance().getPlayerCache(event.getPlayer()).hasKeptInventoryOnDeath())
            return;
        event.setCancelled(false);
    }

}
