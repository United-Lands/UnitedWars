package org.unitedlands.wars.listeners;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.unitedlands.utils.CoordinateUtils;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarNpc;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class EliminatedPlayerCombatListener implements Listener {

    private static final long MESSAGE_COOLDOWN_MILLIS = 2000;
    private static final String ELIMINATED_ENEMY_MESSAGE = "player.war.war-lives.pvp-blocked-self";
    private static final String ELIMINATED_ZONE_MESSAGE = "player.war.war-lives.war-zone-blocked";
    private static final String OUTSIDER_ZONE_MESSAGE = "player.war-zone.interference-blocked";

    private record Block(War war, String messageKey) {
    }

    private final Map<UUID, Long> lastMessageTimes = new HashMap<>();

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lastMessageTimes.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim))
            return;
        if (!(PlayerDeathListener.findKillingEntity(victim, event) instanceof Player attacker))
            return;

        var block = findBlock(attacker, victim);
        if (block == null)
            return;

        event.setCancelled(true);
        sendBlockedMessage(attacker, block);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {

        if (!(event.getPotion().getShooter() instanceof Player attacker))
            return;
        if (!hasHarmfulEffect(event.getPotion().getEffects()))
            return;

        Block firstBlock = null;
        for (var target : event.getAffectedEntities()) {
            var block = findBlock(attacker, target);
            if (block == null)
                continue;
            event.setIntensity(target, 0);
            if (firstBlock == null)
                firstBlock = block;
        }

        if (firstBlock != null)
            sendBlockedMessage(attacker, firstBlock);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAreaEffectCloudApply(AreaEffectCloudApplyEvent event) {

        var cloud = event.getEntity();
        if (!(cloud.getSource() instanceof Player attacker))
            return;

        var effects = new ArrayList<PotionEffect>(cloud.getCustomEffects());
        if (cloud.getBasePotionType() != null)
            effects.addAll(cloud.getBasePotionType().getPotionEffects());
        if (!hasHarmfulEffect(effects))
            return;

        event.getAffectedEntities().removeIf(target -> findBlock(attacker, target) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombustByEntity(EntityCombustByEntityEvent event) {

        if (!(event.getEntity() instanceof LivingEntity victim))
            return;

        var attacker = getPlayerSource(event.getCombuster());
        if (attacker == null)
            return;

        if (findBlock(attacker, victim) != null)
            event.setCancelled(true);
    }

    private Block findBlock(Player attacker, LivingEntity victim) {

        if (attacker.equals(victim))
            return null;
        if (!WarRegistry.instance().anyWarsActive())
            return null;
        if (UnitedWarsConfig.get().worldBlacklist().contains(victim.getWorld().getName()))
            return null;

        var victimFactions = getVictimFactions(victim);
        if (victimFactions.isEmpty())
            return null;

        War eliminatedEnemyWar = null;
        for (var entry : victimFactions.entrySet()) {
            var war = entry.getKey();
            var attackerFaction = war.getPlayerFaction(attacker);
            if (attackerFaction == null || attackerFaction.equals(entry.getValue()))
                continue;
            if (hasLives(attacker, war))
                return null;
            if (eliminatedEnemyWar == null)
                eliminatedEnemyWar = war;
        }
        if (eliminatedEnemyWar != null)
            return new Block(eliminatedEnemyWar, ELIMINATED_ENEMY_MESSAGE);

        var coords = CoordinateUtils.locationToChunkCoordinates(victim.getLocation());
        Block zoneBlock = null;
        for (var war : victimFactions.keySet()) {
            if (!war.hasChunkInWarZone(coords))
                continue;
            var attackerInWar = war.isPlayerInWar(attacker);
            if (attackerInWar && hasLives(attacker, war))
                return null;
            if (zoneBlock == null)
                zoneBlock = new Block(war, attackerInWar ? ELIMINATED_ZONE_MESSAGE : OUTSIDER_ZONE_MESSAGE);
        }
        return zoneBlock;
    }

    private Map<War, WarFaction> getVictimFactions(LivingEntity victim) {
        var factions = new HashMap<War, WarFaction>();
        if (victim instanceof Player victimPlayer) {
            for (var war : WarRegistry.instance().getActivePlayerWars(victimPlayer)) {
                var faction = war.getPlayerFaction(victimPlayer);
                if (faction != null)
                    factions.put(war, faction);
            }
        } else {
            var npc = WarNpc.of(victim);
            if (npc != null)
                factions.put(npc.war(), npc.faction());
        }
        return factions;
    }

    private Player getPlayerSource(Entity entity) {
        if (entity instanceof Player player)
            return player;
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter)
            return shooter;
        return null;
    }

    private boolean hasHarmfulEffect(Collection<PotionEffect> effects) {
        return effects.stream().anyMatch(effect -> effect.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL);
    }

    private void sendBlockedMessage(Player attacker, Block block) {
        var now = System.currentTimeMillis();
        var lastMessage = lastMessageTimes.get(attacker.getUniqueId());
        if (lastMessage != null && now - lastMessage < MESSAGE_COOLDOWN_MILLIS)
            return;
        lastMessageTimes.put(attacker.getUniqueId(), now);
        United.messenger().send(attacker, block.messageKey(), block.war().getCleanTitle());
    }

    private boolean hasLives(Player player, War war) {
        return WarMetaDataManager.instance().getWarLives(player, war) > 0;
    }
}
