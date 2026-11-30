package org.unitedlands.wars.classes.infoscreens;

import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.warcondition.WarConditionReachScore;

import net.kyori.adventure.audience.Audience;

public class WarDeclaredInfoScreen extends UnitedWarInfoScreen {

    public WarDeclaredInfoScreen(War war, Audience viewer) {
        super();
        // Reuse the Unitedlands header style for consistency
        var header = buildHeader(war.getCleanTitle());
        addComponent("header", header);

        var warGoal= war.getWarGoal();
        var warGoalId = warGoal.getId();

        addComponent(viewer, "wargoal", "war-goals." + warGoalId + ".display-name", UnitedWars.instance());
        addComponent(viewer, "wargoal-description", "war-goals." + warGoalId + ".description", UnitedWars.instance(), getTargetName(war));

        addComponent(viewer, "custom-description", "info-screens.war-declared.custom-description", UnitedWars.instance(), war.getSafeDescription());

        // addComponent("description", "war-goals." + warGoalId + ".description", UnitedWars.instance());
        // addComponent("win", "war-goals." + warGoalId + ".win", UnitedWars.instance());
        
        // addComponent("factionHeader", "info-screens.war-declared.faction-header", UnitedWars.instance());


        var factionCounter = 1;
        for (var faction : war.getWarFactions()) {

            var scoreCap = faction.getWinConditions().get(WarConditionReachScore.ID);
            if (scoreCap != null)
            {
                addComponent(viewer, "faction" + factionCounter, 
                    "info-screens.war-declared.faction-entry-maxscore", 
                    UnitedWars.instance(), 
                    faction.getColoredCleanName(),
                    faction.getRole().toString(),
                    String.valueOf(faction.getScore()),
                    String.valueOf(scoreCap)
                );
            } else {
                addComponent(viewer, "faction" + factionCounter, 
                    "info-screens.war-declared.faction-entry", 
                    UnitedWars.instance(), 
                    faction.getColoredCleanName(),
                    faction.getRole().toString(),
                    String.valueOf(faction.getScore())
                );
            }

            factionCounter++;
        }

        addComponent(viewer, "timer", "info-screens.war-declared.timer-info", UnitedWars.instance(), United.formatter().formatDuration(war.getScheduledBeginTime() - System.currentTimeMillis()));

    }

}
