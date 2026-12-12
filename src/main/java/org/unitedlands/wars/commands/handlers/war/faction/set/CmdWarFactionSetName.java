package org.unitedlands.wars.commands.handlers.war.faction.set;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarFactionSet.class, 
    name = "name", 
    description = "Changes a faction's name", 
    usage = "/war faction set name <facion_name> <new_name>", 
    playerOnly = true, 
    catchAll = true
)
public class CmdWarFactionSetName implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return WarRegistry.instance().getLedFactionNames(sender);
        }
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var player = (Player) sender;

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!faction.isFactionLeader(player.getUniqueId())) {
            United.messenger().send(sender, "player.faction.not-faction-leader");
            return;
        }

        if (!WarRegistry.instance().isValidFactionName(args[1])) {
            United.messenger().send(sender, "player.faction.name-invalid");
            return;
        }

        if (!WarRegistry.instance().isFactionNameAvailable(args[1], faction)) {
            United.messenger().send(sender, "player.faction.name-in-use");
            return;
        }

        faction.setName(args[1]);
        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);

        United.messenger().send(player, "player.faction.setname-success", args[1]);
    }

}
