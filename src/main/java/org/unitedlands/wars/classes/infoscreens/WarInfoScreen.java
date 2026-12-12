package org.unitedlands.wars.classes.infoscreens;

import java.util.ArrayList;
import java.util.List;

import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;
import org.unitedlands.wars.managers.WarRegistry;

import net.kyori.adventure.audience.Audience;

public class WarInfoScreen extends UnitedWarInfoScreen {

    public WarInfoScreen(War war, Audience viewer) {
        super();

        // Reuse the Unitedlands header style for consistency
        var header = buildHeader(war.getCleanTitle());
        addComponent("header", header);

        var warGoal = war.getWarGoal();
        var warGoalId = warGoal.getId();

        addComponent(viewer, "wargoal", "war-goals." + warGoalId + ".display-name", UnitedWars.instance());

        addComponent(viewer, "factions-header", "info-screens.war-info.faction-header", UnitedWars.instance());

        var factionCounter = 1;
        for (var faction : war.getWarFactions()) {

            var scoreCap = faction.getWinConditions().get(WarConditionReachScore.ID);
            if (scoreCap != null) {
                addComponent(viewer, "faction" + factionCounter, "info-screens.war-info.faction-entry-maxscore", UnitedWars.instance(), faction.getColoredCleanName(),
                        faction.getRole().toString(), String.valueOf(faction.getScore()), String.valueOf(scoreCap));
            } else {
                addComponent(viewer, "faction" + factionCounter, "info-screens.war-info.faction-entry", UnitedWars.instance(), faction.getColoredCleanName(),
                        faction.getRole().toString(), String.valueOf(faction.getScore()));
            }

            List<String> winConditions = new ArrayList<>();
            for (var entry : faction.getWinConditions().entrySet()) {
                var condition = WarRegistry.instance().getWarCondition(entry.getKey());
                var conditionValueStr = entry.getValue() != null ? " (" + String.valueOf(entry.getValue()) + ")" : "";
                winConditions.add(condition.getDescription(viewer) + conditionValueStr);
            }

            addComponent(viewer, "win-faction-" + factionCounter, "info-screens.war-info.faction-win", UnitedWars.instance(), String.join(", ", winConditions));

            List<String> loseConditions = new ArrayList<>();
            for (var entry : faction.getLoseConditions().entrySet()) {
                var condition = WarRegistry.instance().getWarCondition(entry.getKey());
                var conditionValueStr = entry.getValue() != null ? "(" + String.valueOf(entry.getValue()) + ")" : "";
                loseConditions.add(condition.getDescription(viewer) + conditionValueStr);
            }

            addComponent(viewer, "lose-faction-" + factionCounter, "info-screens.war-info.faction-lose", UnitedWars.instance(), String.join(", ", loseConditions));

            addComponent(viewer, "divider" + factionCounter, "info-screens.war-info.faction-divider", UnitedWars.instance());
            factionCounter++;
        }

        List<String> zoneStrings = new ArrayList<>();
        for (var zone : war.getWarZones()) {
            var zoneString = zone.getName();
            switch (zone.getType()) {
            case "settlement":
                zoneString = United.messenger().get(viewer, "info-screens.war-info.zone-settlement", UnitedWars.instance(), zone.getName());
                break;
            case "region":
                zoneString = United.messenger().get(viewer, "info-screens.war-info.zone-region", UnitedWars.instance(), zone.getName());
                break;
            default:
                break;
            }
            if (zone.isOccupied()) {
                if (zone.getOccupier() != null) {
                    zoneString = "<u><" + zone.getOccupier().getColorHex() + ">" + zoneString + "</" + zone.getOccupier().getColorHex() + "></u>";
                }
            } else {
                if (zone.getFaction() != null) {
                    zoneString = "<" + zone.getFaction().getColorHex() + ">" + zoneString + "</" + zone.getFaction().getColorHex() + ">";
                }
            }
            zoneStrings.add(zoneString);
        }

        addComponent(viewer, "zones-header", "info-screens.war-info.zones-header", UnitedWars.instance());
        addComponent(viewer, "zones", "info-screens.war-info.zones", UnitedWars.instance(), String.join(", ", zoneStrings));

        if (war.isActive()) {
            addComponent(viewer, "timer", "info-screens.war-info.timer-info", UnitedWars.instance(),
                    United.formatter().formatDuration(war.getScheduledEndTime() - System.currentTimeMillis()));
        }
        else {
            addComponent(viewer, "timer", "info-screens.war-declared.timer-info", UnitedWars.instance(), 
                United.formatter().formatDuration(war.getScheduledBeginTime() - System.currentTimeMillis()));

        }
    }

}
