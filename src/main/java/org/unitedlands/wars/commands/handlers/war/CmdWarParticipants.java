package org.unitedlands.wars.commands.handlers.war;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.infoscreens.WarParticipantsScreen;
import org.unitedlands.wars.commands.CmdWar;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWar.class, 
    name = "participants", 
    description = "Shows participants of a war", 
    usage = "/war participants <war>", 
    playerOnly = true
)
public class CmdWarParticipants implements UnitedCommandExecutor {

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

        var warParticipantsScreen = new WarParticipantsScreen(war, sender);
        warParticipantsScreen.send(sender);

    }
    
}
