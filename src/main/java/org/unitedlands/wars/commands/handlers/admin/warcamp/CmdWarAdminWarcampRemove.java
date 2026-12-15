package org.unitedlands.wars.commands.handlers.admin.warcamp;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.utils.WarcampUtils;

@UnitedSubCommand(
    parent = CmdWarAdminWarcamp.class,
    name = "remove",
    description = "Removes a faction's warcamp and restores the terrain underneath",
    usage = "/uwa warcamp remove <faction>",
    catchAll = true
)
public class CmdWarAdminWarcampRemove implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarFactions().stream().filter(f -> f.getWarCampLocation() != null).map(WarFaction::getName).toList();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var location = faction.getWarCampLocation();
        if (location == null) {
            United.messenger().send(sender, "admin.warcamp.no-warcamp", faction.getCleanName());
            return;
        }

        var war = faction.getWar();
        var zone = war.getWarcamp(faction);
        if (zone != null)
            WarManager.instance().removeWarZoneFromWar(war, zone);

        WarcampUtils.removeWarcamp(location);

        faction.removeWarCampLocation();
        WarManager.instance().getDatabaseManager().getWarFactionService().save(faction);

        United.logger().info(String.format("%s removed the warcamp of faction '%s' in war '%s'.", sender.getName(), faction.getName(),
                war.getTitle()), "UnitedWars");
        United.messenger().send(sender, Boolean.TRUE.equals(war.isActive()) ? "admin.warcamp.removed-active" : "admin.warcamp.removed-pending",
                faction.getCleanName());
    }

}
