package org.unitedlands.wars.listeners.UnitedLands;

import java.util.ArrayList;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementKeepInventoryEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementRemovedEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementUpdatedEvent;
import org.unitedlands.wars.managers.MilitaryRankManager;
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
        var players = new ArrayList<>(settlement.getOnlinePlayers());

        for (var war : new ArrayList<>(WarRegistry.instance().getWars()))
            WarManager.instance().removeParticipant(war, settlement);

        for (var player : players)
            WarManager.instance().validateMetaData(player);
    }

}
