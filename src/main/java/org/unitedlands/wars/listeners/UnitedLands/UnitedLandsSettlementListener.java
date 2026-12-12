package org.unitedlands.wars.listeners.UnitedLands;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementKeepInventoryEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementRemovedEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementUpdatedEvent;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class UnitedLandsSettlementListener implements Listener {

    @EventHandler
    public void onSettlementKeepInventory(SettlementKeepInventoryEvent event) {
        var coords = event.getSettlementChunk().getCoordinates();
        if (WarRegistry.instance().getActiveWars().stream().anyMatch(w -> w.hasChunkInWarZone(coords)))
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSettlementUpdated(SettlementUpdatedEvent event) {
        MilitaryRankManager.instance().validateMilitaryRanks(event.getSettlement());
    }

    @EventHandler
    public void onSettlementRemoved(SettlementRemovedEvent event) {

        var settlement = event.getSettlement();
        var settlementId = settlement.getUuid();

        Set<War> warsToEnd = new LinkedHashSet<>();
        Set<War> affectedWars = new LinkedHashSet<>();

        for (var war : new ArrayList<>(WarRegistry.instance().getWars())) {

            if (Boolean.TRUE.equals(war.hasEnded()))
                continue;

            for (var faction : war.getWarFactions()) {
                if (settlementId.equals(faction.getFactionLeaderId())) {
                    warsToEnd.add(war);
                } else if (faction.hasSettlement(settlement)) {
                    faction.removeSettlement(settlement);
                    affectedWars.add(war);
                    if (faction.getCountries().isEmpty() && faction.getSettlements().isEmpty())
                        warsToEnd.add(war);
                }
            }

            if (warsToEnd.contains(war))
                continue;

            var removedZones = war.getWarZones().stream().filter(z -> settlementId.equals(z.getGeopolObjectId())).toList();
            for (var zone : removedZones) {
                var owningFaction = zone.getFaction();
                WarManager.instance().removeWarZoneFromWar(war, zone);
                affectedWars.add(war);

                if (owningFaction != null && war.getObjectiveWarZones().stream().noneMatch(z -> owningFaction.equals(z.getFaction()))) {
                    United.logger().info("Faction " + owningFaction.getName() + " lost its last war zone with the removal of settlement "
                            + settlement.getName() + ", ending war " + war.getTitle(), "UnitedWars");
                    warsToEnd.add(war);
                }
            }

            if (affectedWars.contains(war) && !warsToEnd.contains(war))
                war.getWarGoal().onSettlementRemoved(war, settlement);
        }

        affectedWars.removeAll(warsToEnd);
        var settlementPlayers = getOnlinePlayers(settlement);

        for (var war : affectedWars) {
            for (var player : settlementPlayers)
                war.removePlayer(player);
            war.refreshOnlinePlayerFactions();
        }

        for (var war : warsToEnd) {
            United.logger().info("Ending war " + war.getTitle() + " after removal of settlement " + settlement.getName(), "UnitedWars");
            WarManager.instance().endWar(war);
        }

        for (var player : settlementPlayers)
            WarManager.instance().validateMetaData(player);
    }

    private Set<Player> getOnlinePlayers(Settlement settlement) {
        Set<Player> players = new LinkedHashSet<>();
        for (var citizen : settlement.getCitizens()) {
            var player = Bukkit.getPlayer(citizen.getUuid());
            if (player != null)
                players.add(player);
        }
        return players;
    }

}
