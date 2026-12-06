package org.unitedlands.wars.listeners.UnitedLands;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.unitedlands.annotations.UnitedListener;
import org.unitedlands.unitedlands.classes.GeopolAttribute;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.events.DataLoadedEvent;
import org.unitedlands.unitedlands.classes.events.country.CountryCreatedEvent;
import org.unitedlands.unitedlands.classes.events.settlement.SettlementCreatedEvent;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;

@UnitedListener
public class UnitedLandsDataListener implements Listener {

    @EventHandler
    public void onDataLoaded(DataLoadedEvent event) {
        for (var settlement : UnitedLandsDataManager.instance().getSettlements())
            addMissingAttributes(settlement, "Settlement", true);
        for (var country : UnitedLandsDataManager.instance().getCountries())
            addMissingAttributes(country, "Country", true);
    }

    @EventHandler
    public void onSettlementCreated(SettlementCreatedEvent event) {
        addMissingAttributes(event.getSettlement(), "Settlement", false);
    }

    @EventHandler
    public void onCountryCreated(CountryCreatedEvent event) {
        addMissingAttributes(event.getCountry(), "Country", false);
    }

    private void addMissingAttributes(GeopolObject geopolObject, String type, boolean log) {
        var defaults = UnitedWarsConfig.get().geopolAttributeDefaults();
        boolean changed = false;
        for (var key : defaults.keys()) {
            if (!geopolObject.hasAttribute(key)) {
                if (log)
                    United.logger().info(type + " " + geopolObject.getName() + " is missing attribute " + key + ", adding...", "UnitedWars");
                geopolObject.addAttribute(key, new GeopolAttribute(defaults.get(key)));
                changed = true;
            }
        }
        if (changed)
            geopolObject.save();
    }
}
