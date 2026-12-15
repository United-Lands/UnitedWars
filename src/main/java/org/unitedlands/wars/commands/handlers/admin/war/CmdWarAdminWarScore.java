package org.unitedlands.wars.commands.handlers.admin.war;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminWar.class,
    name = "score",
    description = "Shows, sets or changes the score of a war faction",
    usage = "/uwa war score <faction> [set|add <value>]",
    catchAll = true
)
public class CmdWarAdminWarScore implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> WarRegistry.instance().getWarFactionNames();
            case 2 -> List.of("set", "add");
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1 && args.length != 3) {
            sendUsage(sender);
            return;
        }

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var war = faction.getWar();

        if (args.length == 1) {
            United.messenger().send(sender, "admin.war.score.show", faction.getCleanName(), war.getCleanTitle(),
                    String.valueOf(faction.getScore()));
            return;
        }

        var isSet = args[1].equalsIgnoreCase("set");
        if (!isSet && !args[1].equalsIgnoreCase("add")) {
            sendUsage(sender);
            return;
        }

        int value;
        try {
            value = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            United.messenger().send(sender, "admin.war.score.invalid-value", args[2]);
            return;
        }

        var oldScore = faction.getScore();
        if (isSet)
            faction.setScore(value);
        else
            faction.addScore(value);
        var newScore = faction.getScore();

        United.logger().info(String.format("%s changed the score of faction '%s' in war '%s' from %d to %d.", sender.getName(), faction.getName(),
                war.getTitle(), oldScore, newScore), "UnitedWars");
        United.messenger().send(sender, "admin.war.score.success", faction.getCleanName(), String.valueOf(oldScore), String.valueOf(newScore));

        if (WarManager.instance().checkWarEnd(war))
            United.messenger().send(sender, "admin.war.score.war-ended", war.getCleanTitle());
    }

}
