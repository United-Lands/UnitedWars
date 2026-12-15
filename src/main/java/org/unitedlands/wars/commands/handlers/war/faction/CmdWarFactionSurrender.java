package org.unitedlands.wars.commands.handlers.war.faction;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarFaction.class,
    name = "surrender",
    description = "Surrenders your faction in an ongoing war",
    usage = "/war faction surrender <faction_name>",
    playerOnly = true,
    catchAll = true
)
public class CmdWarFactionSurrender implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getLedFactionNames(sender);
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var player = (Player) sender;

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!canSurrender(player, faction))
            return;

        var title = United.messenger().get("player.faction.surrender.confirm", faction.getCleanName(), faction.getWar().getCleanTitle());

        new Confirmation("war-surrender")
                .setValidator(() -> canSurrender(player, faction))
                .setRunnable(() -> {
                    faction.setLost(true);
                    United.logger().info(String.format("%s surrendered faction '%s' in war '%s'.", player.getName(), faction.getName(),
                            faction.getWar().getTitle()), "UnitedWars");
                    United.messenger().broadcast("player.faction.surrender.surrendered", faction.getColoredName(),
                            faction.getWar().getCleanTitle());
                    WarManager.instance().checkWarEnd(faction.getWar());
                })
                .setTitle(title)
                .setSender(player)
                .setReceiver(player)
                .send();
    }

    private boolean canSurrender(Player player, WarFaction faction) {
        if (!faction.isFactionLeader(player.getUniqueId())) {
            United.messenger().send(player, "player.faction.not-faction-leader");
            return false;
        }

        var war = faction.getWar();
        if (war == null || Boolean.TRUE.equals(war.hasEnded())) {
            United.messenger().send(player, "player.faction.surrender.war-over");
            return false;
        }

        if (!Boolean.TRUE.equals(war.isActive())) {
            United.messenger().send(player, "player.faction.surrender.war-not-active");
            return false;
        }

        if (faction.hasLost()) {
            United.messenger().send(player, "player.faction.surrender.already-lost");
            return false;
        }

        return true;
    }

}
