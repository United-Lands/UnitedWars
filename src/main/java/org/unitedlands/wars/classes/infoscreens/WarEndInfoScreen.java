package org.unitedlands.wars.classes.infoscreens;

import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.managers.WarRegistry;

import net.kyori.adventure.audience.Audience;

public class WarEndInfoScreen extends UnitedWarInfoScreen {

    public WarEndInfoScreen(War war, Audience viewer) {
        super();

        var header = buildHeader(war.getCleanTitle());
        addComponent("header", header);

        var warGoal = war.getWarGoal();
        var warGoalId = warGoal.getId();

        addComponent(viewer, "wargoal", "war-goals." + warGoalId + ".display-name", UnitedWars.instance());

        addComponent(viewer, "info", "info-screens.war-end.info", UnitedWars.instance());

        if (war.getWinningFaction() != null) {

            var faction = war.getWinningFaction();

            addComponent(viewer, "winner", "info-screens.war-end.winner", UnitedWars.instance(), faction.getColoredCleanName(), faction.getRole().toString());

            if (war.getWinningCondition() != null) {
                var condition = WarRegistry.instance().getWarCondition(war.getWinningCondition());
                addComponent(viewer, "win-condition", "info-screens.war-end.win-condition", UnitedWars.instance(), condition.getDescription(viewer));
            } else {
                addComponent(viewer, "win-condition", "info-screens.war-end.win-by-highest-score", UnitedWars.instance());
            }

        } else {
            addComponent(viewer, "draw", "info-screens.war-end.draw", UnitedWars.instance());
        }

        var reward = United.messenger().get(viewer, warGoal.getEndMessageKey(war), UnitedWars.instance());
        addComponent(viewer, "reward", "info-screens.war-end.reward", UnitedWars.instance(), reward);

    }

}
