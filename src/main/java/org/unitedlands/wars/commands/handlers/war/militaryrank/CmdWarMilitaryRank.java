package org.unitedlands.wars.commands.handlers.war.militaryrank;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.managers.PermissionManager;
import org.unitedlands.wars.commands.CmdWar;

@UnitedSubCommand(
    parent          = CmdWar.class,
    name            = "militaryrank",
    playerOnly      = true
)
public class CmdWarMilitaryRank implements UnitedCommandExecutor {

    public static final String COUNTRY_PERMISSION = "country.manage.military-ranks";
    public static final String SETTLEMENT_PERMISSION = "settlement.manage.military-ranks";

    public static boolean canManageMilitaryRanks(Citizen citizen) {
        var permission = citizen.getCountry() != null ? COUNTRY_PERMISSION : SETTLEMENT_PERMISSION;
        return PermissionManager.instance().hasRankPermission(permission, citizen);
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

    }

}
