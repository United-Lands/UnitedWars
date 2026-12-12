package org.unitedlands.wars.commands.handlers.war;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.infoscreens.WarInfoScreen;
import org.unitedlands.wars.commands.CmdWar;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWar.class, 
    name = "info", 
    description = "Shows information on a war", 
    usage = "/war info <war>", 
    playerOnly = true
)
public class CmdWarInfo implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarTitles();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var warInfoScreen = new WarInfoScreen(war, sender);
        warInfoScreen.send(sender);

    }

}
