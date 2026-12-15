package org.unitedlands.wars.commands.handlers.admin.faction;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;

@UnitedSubCommand(
    parent          = CmdWarAdminFaction.class,
    name            = "set"
)
public class CmdWarAdminFactionSet implements UnitedCommandExecutor {

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

    }

}
