package org.unitedlands.wars.managers;

import java.util.ArrayList;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;

public class MercenaryManager {

    private static MercenaryManager instance;

    public static MercenaryManager instance() {
        return instance;
    }

    private final DatabaseManager databaseManager;

    public MercenaryManager(DatabaseManager databaseManager) {
        instance = this;
        this.databaseManager = databaseManager;
    }

    public String validateMercenary(WarFaction faction, Citizen citizen, Player player) {
        if (WarRegistry.instance().getWarFaction(faction.getUuid()) == null)
            return "faction-gone";
        if (faction.getMercenaries().contains(citizen))
            return "already-mercenary";
        if (faction.getMercenaryCount() >= faction.getMaxMercenaries())
            return "limit-reached";
        if (citizen.hasSettlement() && faction.getWar().isParticipant(citizen.getSettlement()))
            return "participant";
        if (!WarRegistry.instance().getPlayerWars(player).isEmpty())
            return "player-in-war";
        if (!MilitaryRankManager.instance().hasMilitaryRank(citizen))
            return "no-military-rank";
        return null;
    }

    public boolean hasMercenariesInWar(War war, GeopolObject geopolObject) {
        for (var warFaction : war.getWarFactions()) {
            for (var mercenary : warFaction.getMercenaries()) {
                var settlement = mercenary.getSettlement();
                if (settlement == null)
                    continue;
                if (geopolObject.equals(settlement) || geopolObject.equals(settlement.getCountry()))
                    return true;
            }
        }
        return false;
    }

    public void addMercenary(WarFaction faction, Citizen citizen) {
        faction.addMercenary(citizen);
        databaseManager.getWarFactionService().save(faction);
        faction.getWar().refreshOnlinePlayerFactions();
    }

    public void removeMercenary(WarFaction faction, Citizen citizen) {
        faction.removeMercenary(citizen);
        databaseManager.getWarFactionService().save(faction);

        var player = Bukkit.getPlayer(citizen.getUuid());
        if (player == null)
            return;

        var war = faction.getWar();
        if (faction.equals(war.getPlayerFaction(player))) {
            war.removePlayer(player);
            WarMetaDataManager.instance().removeFactionPermission(player, faction);
        }
        war.refreshOnlinePlayerFactions();
    }

    public void removeConflictingMercenaries(War war) {
        for (var faction : war.getWarFactions()) {
            for (var mercenary : new ArrayList<>(faction.getMercenaries())) {
                if (!mercenary.hasSettlement() || !war.isParticipant(mercenary.getSettlement()))
                    continue;

                removeMercenary(faction, mercenary);
                United.logger().info("Removed mercenary " + mercenary.getName() + " from faction " + faction.getName()
                        + " because their settlement or country joined the war " + war.getTitle(), "UnitedWars");

                var player = Bukkit.getPlayer(mercenary.getUuid());
                if (player != null)
                    United.messenger().send(player, "player.mercenary.remove.home-joined", faction.getCleanName(), war.getCleanTitle());
            }
        }
    }

}
