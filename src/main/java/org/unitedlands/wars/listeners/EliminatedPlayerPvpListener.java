package org.unitedlands.wars.listeners;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class EliminatedPlayerPvpListener implements Listener {

    private static final long MESSAGE_COOLDOWN_MILLIS = 2000;

    private final Map<UUID, Long> lastMessageTimes = new HashMap<>();

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lastMessageTimes.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {

        if (!WarManager.instance().anyWarsActive())
            return;
        if (!(event.getEntity() instanceof Player victim))
            return;
        if (!(PlayerDeathListener.findKillingEntity(victim, event) instanceof Player attacker))
            return;
        if (attacker.equals(victim))
            return;
        if (UnitedWarsConfig.get().worldBlacklist().contains(victim.getWorld().getName()))
            return;

        War blockingWar = null;
        for (var war : WarManager.instance().getActivePlayerWars(victim)) {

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

        var now = System.currentTimeMillis();
        var lastMessage = lastMessageTimes.get(attacker.getUniqueId());
        if (lastMessage != null && now - lastMessage < MESSAGE_COOLDOWN_MILLIS)
            return;
        lastMessageTimes.put(attacker.getUniqueId(), now);

        if (!hasLives(attacker, blockingWar)) {
            United.messenger().send(attacker, "player.war.war-lives.pvp-blocked-self", blockingWar.getCleanTitle());
        } else {
            United.messenger().send(attacker, "player.war.war-lives.pvp-blocked-target", victim.getName(), blockingWar.getCleanTitle());
        }
    }

    private boolean hasLives(Player player, War war) {
        return WarMetaDataManager.instance().getWarLives(player, war) > 0;
    }
}
