package org.unitedlands.wars.commands.handlers.admin.faction;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminFaction.class,
    name = "surrender",
    description = "Makes a faction surrender in a pending or active war",
    usage = "/uwa faction surrender <faction>",
    catchAll = true
)
public class CmdWarAdminFactionSurrender implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarFactions().stream()
                    .filter(f -> !f.hasLost())
                    .map(WarFaction::getName)
                    .toList();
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

        var war = faction.getWar();

        if (faction.hasLost()) {
            United.messenger().send(sender, "admin.faction.surrender.already-lost", faction.getCleanName());
            return;
        }

        faction.setLost(true);

        United.logger().info(String.format("%s made faction '%s' surrender in war '%s'.", sender.getName(), faction.getName(), war.getTitle()),
                "UnitedWars");
        United.messenger().broadcast("player.faction.surrender.surrendered", faction.getColoredName(), war.getCleanTitle());
        United.messenger().send(sender, "admin.faction.surrender.success", faction.getCleanName());

        if (WarManager.instance().checkWarEnd(war))
            United.messenger().send(sender, "admin.faction.surrender.war-ended", war.getCleanTitle());
    }

}
