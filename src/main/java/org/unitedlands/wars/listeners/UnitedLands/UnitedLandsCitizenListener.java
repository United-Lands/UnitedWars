package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.citizen.CitizenUpdatedEvent;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedListener
public class UnitedLandsCitizenListener implements Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCitizenUpdated(CitizenUpdatedEvent event) {
        WarMetaDataManager.instance().validateMilitaryRankMetaData(event.getCitizen());

        var warManager = WarManager.instance();
        if (!warManager.anyWarsPending() && !warManager.anyWarsActive())
            return;

        var player = Bukkit.getPlayer(event.getCitizen().getUuid());
        if (player == null)
            return;

        if (warManager.refreshPlayer(player))
            SiegeManager.instance().updateSieges();
    }

}
