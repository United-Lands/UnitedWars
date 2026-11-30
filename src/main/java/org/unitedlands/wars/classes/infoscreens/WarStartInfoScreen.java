package org.unitedlands.wars.classes.infoscreens;

import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;

import net.kyori.adventure.audience.Audience;

public class WarStartInfoScreen extends UnitedWarInfoScreen {

    public WarStartInfoScreen(War war, Audience viewer) {
        super();

        var header = buildHeader(war.getCleanTitle());
        addComponent("header", header);

        var warGoal = war.getWarGoal();
        var warGoalId = warGoal.getId();

        addComponent(viewer, "wargoal", "war-goals." + warGoalId + ".display-name", UnitedWars.instance());

        addComponent(viewer, "info", "info-screens.war-start.info", UnitedWars.instance(),
            United.formatter().formatDuration(war.getScheduledEndTime() - System.currentTimeMillis()),
            war.getSafeTitle()
        );

    }

}
