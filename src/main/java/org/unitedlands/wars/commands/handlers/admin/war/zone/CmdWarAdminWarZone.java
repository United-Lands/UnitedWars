package org.unitedlands.wars.commands.handlers.admin.war.zone;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.warzone.WarZone;
import org.unitedlands.wars.commands.handlers.admin.war.CmdWarAdminWar;

@UnitedSubCommand(
    parent          = CmdWarAdminWar.class,
    name            = "zone"
)
public class CmdWarAdminWarZone implements UnitedCommandExecutor {

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

    }

    static String getZoneArgument(WarZone zone) {
        var name = zone.getName();
        return name == null ? zone.getUuid().toString() : name.replace(' ', '_');
    }

    static List<String> getZoneArguments(War war) {
        return war.getObjectiveWarZones().stream().map(CmdWarAdminWarZone::getZoneArgument).toList();
    }

    static WarZone findZone(War war, String argument) {
        return war.getObjectiveWarZones().stream().filter(z -> getZoneArgument(z).equalsIgnoreCase(argument)).findFirst().orElse(null);
    }

}
