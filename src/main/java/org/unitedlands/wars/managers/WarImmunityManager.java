package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.List;

import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.metadata.LongMetaDataField;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFactionRole;

public class WarImmunityManager {

    private static WarImmunityManager instance;

    private static final String IMMUNITY_KEY = "unitedwars_war_immunity";

    public static WarImmunityManager instance() {
        return instance;
    }

    public WarImmunityManager() {
        instance = this;
    }

    public void grantImmunities(War war) {
        var winner = war.getWinningFaction();
        if (winner == null)
            return;

        var expiresAt = System.currentTimeMillis() + UnitedWarsConfig.get().warImmunityDuration() * 60_000L;
        var dataManager = UnitedLandsDataManager.instance();

        for (var faction : war.getWarFactions()) {
            if (faction.equals(winner) || faction.getRole() != WarFactionRole.DEFENDER)
                continue;
            for (var country : faction.getCountries()) {
                if (dataManager.getCountry(country.getUuid()) != null)
                    grantImmunity(country, expiresAt);
            }
            for (var settlement : faction.getSettlements()) {
                if (dataManager.getSettlement(settlement.getUuid()) != null)
                    grantImmunity(settlement, expiresAt);
            }
        }
    }

    public void grantImmunity(GeopolObject geopolObject, long expiresAt) {
        var currentExpiry = getImmunityExpiry(geopolObject);
        if (currentExpiry != null && currentExpiry >= expiresAt)
            return;
        geopolObject.addMetadata(new LongMetaDataField(IMMUNITY_KEY, expiresAt, "War Immunity", false));
        geopolObject.save();
    }

    public void setImmunity(GeopolObject geopolObject, long expiresAt) {
        geopolObject.addMetadata(new LongMetaDataField(IMMUNITY_KEY, expiresAt, "War Immunity", false));
        geopolObject.save();
    }

    public boolean clearImmunity(GeopolObject geopolObject) {
        if (!geopolObject.hasMetadata(IMMUNITY_KEY))
            return false;
        geopolObject.removeMetadata(IMMUNITY_KEY);
        geopolObject.save();
        return true;
    }

    public Long getImmunityExpiry(GeopolObject geopolObject) {
        var field = geopolObject.getMetadata(IMMUNITY_KEY);
        if (field != null && field.getValue() instanceof Number expiry)
            return expiry.longValue();
        return null;
    }

    public boolean hasImmunity(GeopolObject geopolObject) {
        var expiry = getImmunityExpiry(geopolObject);
        return expiry != null && expiry > System.currentTimeMillis();
    }

    public void removeExpiredImmunities() {
        var dataManager = UnitedLandsDataManager.instance();
        List<GeopolObject> geopolObjects = new ArrayList<>(dataManager.getCountries());
        geopolObjects.addAll(dataManager.getSettlements());

        for (var geopolObject : geopolObjects) {
            if (removeExpiredImmunity(geopolObject))
                United.messenger().broadcast("war-immunity-expired", geopolObject.getCleanName());
        }
    }

    private boolean removeExpiredImmunity(GeopolObject geopolObject) {
        if (!geopolObject.hasMetadata(IMMUNITY_KEY) || hasImmunity(geopolObject))
            return false;
        geopolObject.removeMetadata(IMMUNITY_KEY);
        geopolObject.save();
        return true;
    }

}
