package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.events.citizen.CitizenUpdatedEvent;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedListener
public class UnitedLandsCitizenListener implements Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCitizenUpdated(CitizenUpdatedEvent event) {
        MilitaryRankManager.instance().validateMilitaryRank(event.getCitizen());

        var registry = WarRegistry.instance();
        if (!registry.anyWarsPending() && !registry.anyWarsActive())
            return;

        var player = Bukkit.getPlayer(event.getCitizen().getUuid());
        if (player == null)
            return;

        if (WarManager.instance().refreshPlayer(player))
            SiegeManager.instance().updateSieges();
    }

}
