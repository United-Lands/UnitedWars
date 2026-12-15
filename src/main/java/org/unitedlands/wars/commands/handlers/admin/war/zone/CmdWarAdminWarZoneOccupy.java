package org.unitedlands.wars.commands.handlers.admin.war.zone;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminWarZone.class,
    name = "occupy",
    description = "Sets a war zone of an active war as occupied by a faction",
    usage = "/uwa war zone occupy <war> <zone> <faction>",
    catchAll = true
)
public class CmdWarAdminWarZoneOccupy implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getActiveWarTitles();

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null)
            return null;

        return switch (args.length) {
            case 2 -> CmdWarAdminWarZone.getZoneArguments(war);
            case 3 -> war.getWarFactions().stream().filter(f -> !f.hasLost()).map(WarFaction::getName).toList();
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 3) {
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

        var faction = WarRegistry.instance().getWarFaction(args[2]);
        if (faction == null || !war.equals(faction.getWar())) {
            United.messenger().send(sender, "errors.object-not-found", args[2]);
            return;
        }

        if (faction.hasLost()) {
            United.messenger().send(sender, "admin.war.zone.faction-lost", faction.getCleanName());
            return;
        }

        if (zone.isOccupied() && faction.equals(zone.getOccupier())) {
            United.messenger().send(sender, "admin.war.zone.already-occupied", zone.getName(), faction.getCleanName());
            return;
        }

        zone.setOccupied(true);
        zone.setOccupier(faction);
        zone.setSiegeEnabled(false);

        United.logger().info(String.format("%s set war zone '%s' in war '%s' as occupied by faction '%s'.", sender.getName(), zone.getName(),
                war.getTitle(), faction.getName()), "UnitedWars");
        United.messenger().send(sender, "admin.war.zone.occupy-success", zone.getName(), faction.getCleanName());

        if (WarManager.instance().checkWarEnd(war))
            United.messenger().send(sender, "admin.war.zone.war-ended", war.getCleanTitle());
    }

}
