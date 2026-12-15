package org.unitedlands.wars.commands.handlers.admin.faction;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.utils.ColorUtils;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminFactionSet.class,
    name = "color",
    description = "Changes any war faction's color",
    usage = "/uwa faction set color <faction_name> <hex_color>",
    catchAll = true
)
public class CmdWarAdminFactionSetColor implements UnitedCommandExecutor {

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

        if (!ColorUtils.isValidHexColor(args[1])) {
            United.messenger().send(sender, "errors.invalid-color");
            return;
        }

        faction.setColor(ColorUtils.hexToColor(args[1]).getRGB());
        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);

        United.logger().info(String.format("%s changed the color of faction '%s' in war '%s' to %s.", sender.getName(), faction.getName(),
                faction.getWar().getTitle(), args[1]), "UnitedWars");
        United.messenger().send(sender, "admin.faction.setcolor-success", faction.getCleanName(), args[1]);
    }

}
