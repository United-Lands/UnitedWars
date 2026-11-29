package org.unitedlands.wars.commands.handlers.war.mercenary;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Confirmation;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;

@UnitedSubCommand(
    parent = CmdWarMercenary.class,
    name = "add",
    description = "Invites a player to fight as a mercenary for a war faction",
    usage = "/war mercenary add <faction> <player>",
    catchAll = true
)
public class CmdWarMercenaryAdd implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            var player = (Player) sender;
            var playerWars = WarManager.instance().getPlayerWars(player);
            if (playerWars.size() > 0) {
                List<WarFaction> playerFactions = new ArrayList<>();
                for (var war : playerWars) {
                    playerFactions.add(war.getPlayerFaction(player));
                }
                return playerFactions.stream().map(WarFaction::getName).toList();
            }
        } else if (args.length == 2) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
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

        var faction = WarManager.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!faction.isFactionLeader(player.getUniqueId())) {
            United.messenger().send(sender, "player.faction.not-faction-leader");
            return;
        }

        var targetPlayer = Bukkit.getPlayer(args[1]);
        if (targetPlayer == null || !targetPlayer.isOnline()) {
            United.messenger().send(sender, "errors.player-not-found", args[1]);
            return;
        }

        var targetCitizen = UnitedLandsDataManager.instance().getCitizen(targetPlayer);
        if (targetCitizen == null) {
            United.messenger().send(sender, "errors.player-not-found", args[1]);
            return;
        }

        var error = WarManager.instance().validateMercenary(faction, targetCitizen, targetPlayer);
        if (error != null) {
            United.messenger().send(sender, "player.mercenary.add." + error);
            return;
        }

        var leaderId = player.getUniqueId();
        var title = United.messenger().get("player.mercenary.add.confirm", player.getName(), faction.getCleanName(), faction.getWar().getCleanTitle());

        new Confirmation("mercenary-invite")
                .setValidator(() -> revalidate(faction, targetCitizen, targetPlayer, leaderId))
                .setRunnable(() -> {
                    WarManager.instance().addMercenary(faction, targetCitizen);

                    United.messenger().send(targetPlayer, "player.mercenary.add.joined", faction.getCleanName(), faction.getWar().getCleanTitle());
                    var leader = Bukkit.getPlayer(leaderId);
                    if (leader != null)
                        United.messenger().send(leader, "player.mercenary.add.success", targetPlayer.getName(), faction.getCleanName());
                })
                .setTitle(title)
                .setSender(player)
                .setReceiver(targetPlayer)
                .send();
    }

    private boolean revalidate(WarFaction faction, Citizen targetCitizen, Player targetPlayer, UUID leaderId) {
        var leader = Bukkit.getPlayer(leaderId);

        if (!faction.isFactionLeader(leaderId)) {
            United.messenger().send(targetPlayer, "player.mercenary.add.invite-invalid");
            return false;
        }

        var error = WarManager.instance().validateMercenary(faction, targetCitizen, targetPlayer);
        if (error != null) {
            United.messenger().send(targetPlayer, "player.mercenary.add.invite-invalid");
            if (leader != null)
                United.messenger().send(leader, "player.mercenary.add." + error);
            return false;
        }

        return true;
    }

}
