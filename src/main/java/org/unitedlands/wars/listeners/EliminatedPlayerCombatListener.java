package org.unitedlands.wars.listeners;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarNpc;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class EliminatedPlayerCombatListener implements Listener {

    private static final long MESSAGE_COOLDOWN_MILLIS = 2000;

    private final Map<UUID, Long> lastMessageTimes = new HashMap<>();

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lastMessageTimes.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {

        if (!WarRegistry.instance().anyWarsActive())
            return;
        if (!(event.getEntity() instanceof LivingEntity victim))
            return;
        if (UnitedWarsConfig.get().worldBlacklist().contains(victim.getWorld().getName()))
            return;

        var attacker = PlayerDeathListener.findKillingEntity(victim, event);
        if (attacker == null || attacker.equals(victim))
            return;

        if (attacker instanceof Player attackingPlayer) {
            if (victim instanceof Player victimPlayer) {
                handlePlayerAttacksPlayer(event, attackingPlayer, victimPlayer);
            } else {
                handlePlayerAttacksNpc(event, attackingPlayer, victim);
            }
        } else if (victim instanceof Player victimPlayer) {
            var npc = WarNpc.of(attacker);
            if (npc != null && isEliminatedEnemy(victimPlayer, npc))
                event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onNpcTarget(EntityTargetLivingEntityEvent event) {

        if (!WarRegistry.instance().anyWarsActive())
            return;
        if (!(event.getTarget() instanceof Player target))
            return;

        var npc = WarNpc.of(event.getEntity());
        if (npc != null && isEliminatedEnemy(target, npc))
            event.setCancelled(true);
    }

    private void handlePlayerAttacksPlayer(EntityDamageByEntityEvent event, Player attacker, Player victim) {

        War blockingWar = null;
        for (var war : WarRegistry.instance().getActivePlayerWars(victim)) {

            var victimFaction = war.getPlayerFaction(victim);
            var attackerFaction = war.getPlayerFaction(attacker);
            if (victimFaction == null || attackerFaction == null || victimFaction.equals(attackerFaction))
                continue;

            if (hasLives(attacker, war) && hasLives(victim, war))
                return;

            if (blockingWar == null)
                blockingWar = war;
        }

        if (blockingWar == null)
            return;

        event.setCancelled(true);

        if (!hasLives(attacker, blockingWar)) {
            sendBlockedMessage(attacker, "player.war.war-lives.pvp-blocked-self", blockingWar.getCleanTitle());
        } else {
            sendBlockedMessage(attacker, "player.war.war-lives.pvp-blocked-target", victim.getName(), blockingWar.getCleanTitle());
        }
    }

    private void handlePlayerAttacksNpc(EntityDamageByEntityEvent event, Player attacker, Entity victim) {

        var npc = WarNpc.of(victim);
        if (npc == null || !isEliminatedEnemy(attacker, npc))
            return;

        event.setCancelled(true);
        sendBlockedMessage(attacker, "player.war.war-lives.pvp-blocked-self", npc.war().getCleanTitle());
    }

    private boolean isEliminatedEnemy(Player player, WarNpc npc) {
        var playerFaction = npc.war().getPlayerFaction(player);
        if (playerFaction == null || playerFaction.equals(npc.faction()))
            return false;
        return !hasLives(player, npc.war());
    }

    private void sendBlockedMessage(Player attacker, String messageKey, Object... args) {
        var now = System.currentTimeMillis();
        var lastMessage = lastMessageTimes.get(attacker.getUniqueId());
        if (lastMessage != null && now - lastMessage < MESSAGE_COOLDOWN_MILLIS)
            return;
        lastMessageTimes.put(attacker.getUniqueId(), now);
        United.messenger().send(attacker, messageKey, args);
    }

    private boolean hasLives(Player player, War war) {
        return WarMetaDataManager.instance().getWarLives(player, war) > 0;
    }
}
