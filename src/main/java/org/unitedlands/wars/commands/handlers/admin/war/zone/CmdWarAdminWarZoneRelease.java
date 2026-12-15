package org.unitedlands.wars.commands.handlers.admin.war.zone;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminWarZone.class,
    name = "release",
    description = "Ends the occupation of a war zone and resets its siege progress",
    usage = "/uwa war zone release <war> <zone>",
    catchAll = true
)
public class CmdWarAdminWarZoneRelease implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getActiveWarTitles();

        if (args.length == 2) {
            var war = WarRegistry.instance().getWar(args[0]);
            return war == null ? null : CmdWarAdminWarZone.getZoneArguments(war);
        }

        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!Boolean.TRUE.equals(war.isActive())) {
            United.messenger().send(sender, "admin.war.zone.war-not-active", war.getCleanTitle());
            return;
        }

        var zone = CmdWarAdminWarZone.findZone(war, args[1]);
        if (zone == null) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        if (!zone.isOccupied()) {
            United.messenger().send(sender, "admin.war.zone.not-occupied", zone.getName());
            return;
        }

        var previousOccupier = zone.getOccupier();

        SiegeManager.instance().cleanupSiegeChunks(zone);
        zone.setOccupied(false);
        zone.setOccupier(zone.getFaction());
        war.updateSiegesInWarZones();
        WarManager.instance().saveChangedData();

        United.logger().info(String.format("%s released war zone '%s' in war '%s' from the occupation by faction '%s'.", sender.getName(),
                zone.getName(), war.getTitle(), previousOccupier != null ? previousOccupier.getName() : "none"), "UnitedWars");
        United.messenger().send(sender, "admin.war.zone.release-success", zone.getName());
    }

}
