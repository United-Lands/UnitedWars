package org.unitedlands.wars.commands.handlers.admin.war;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminWar.class, 
    name = "end", 
    description = "Force-ends a pending or ongoing war", 
    usage = "/uwa war end <war> <winning_faction|DRAW> [win_condition]", 
    catchAll = true)

public class CmdWarAdminWarEnd implements UnitedCommandExecutor {

    
    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        switch (args.length) {
            case 1:
                return WarRegistry.instance().getWarTitles();
            case 2:
                var war = WarRegistry.instance().getWar(args[0]);
                if (war == null)
                    return null;
                List<String> factionNames = new ArrayList<>(war.getWarFactions().stream().filter(f -> !f.hasLost()).map(WarFaction::getName).toList());
                factionNames.add(WarRegistry.DRAW);
                return factionNames;
            case 3:
                if (!args[1].equalsIgnoreCase(WarRegistry.DRAW)) {
                    var faction = WarRegistry.instance().getWarFaction(args[1]);
                    if (faction == null)
                        return null;
                    return faction.getWinConditions().keySet().stream().toList();
                }
            default:
                break;
        };

        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        var isDraw = args.length >= 2 && args[1].equalsIgnoreCase(WarRegistry.DRAW);
        if (args.length < 2 || args.length > 3 || (isDraw && args.length > 2)) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (isDraw) {
            war.setWinningFaction(null);
            war.setWinningCondition(null);
        } else {
            var winningFaction = WarRegistry.instance().getWarFaction(args[1]);
            if (winningFaction == null || !war.equals(winningFaction.getWar())) {
                United.messenger().send(sender, "errors.object-not-found", args[1]);
                return;
            }

            if (winningFaction.hasLost()) {
                United.messenger().send(sender, "admin.war.end.winner-lost", winningFaction.getCleanName());
                return;
            }

            if (args.length > 2 && !winningFaction.getWinConditions().containsKey(args[2])) {
                United.messenger().send(sender, "errors.object-not-found", args[2]);
                return;
            }

            war.setWinningFaction(winningFaction);
            war.setWinningCondition(args.length > 2 ? args[2] : null);
        }

        WarManager.instance().endWar(war);

        var winner = war.getWinningFaction();
        var outcome = winner == null ? WarRegistry.DRAW : winner.getName();
        United.logger().info(String.format("%s force-ended war '%s' with outcome: %s.", sender.getName(), war.getTitle(), outcome), "UnitedWars");
        United.messenger().send(sender, "admin.war.end.success", war.getCleanTitle(), winner == null ? WarRegistry.DRAW : winner.getCleanName());
    }

}
