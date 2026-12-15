package org.unitedlands.wars.commands.handlers.admin.faction;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminFactionSet.class,
    name = "name",
    description = "Changes any war faction's name",
    usage = "/uwa faction set name <faction_name> <new_name>",
    catchAll = true
)
public class CmdWarAdminFactionSetName implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarFactionNames();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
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

        var oldName = faction.getName();
        faction.setName(args[1]);
        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);

        United.logger().info(String.format("%s renamed faction '%s' to '%s' in war '%s'.", sender.getName(), oldName, args[1],
                faction.getWar().getTitle()), "UnitedWars");
        United.messenger().send(sender, "admin.faction.setname-success", oldName, args[1]);
    }

}
