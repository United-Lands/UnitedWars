package org.unitedlands.wars.commands.handlers.admin.war;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.SiegeManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarMetaDataManager;

@UnitedSubCommand(
    parent = CmdWarAdminWar.class,
    name = "lives",
    description = "Shows or sets a player's war lives in a war",
    usage = "/uwa war lives <war> <player> [lives]",
    catchAll = true
)
public class CmdWarAdminWarLives implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> WarRegistry.instance().getWarTitles();
            case 2 -> UnitedLandsDataManager.instance().getCitizenNames();
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length < 2 || args.length > 3) {
            sendUsage(sender);
            return;
        }

        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var citizen = UnitedLandsDataManager.instance().getCitizen(args[1]);
        if (citizen == null) {
            United.messenger().send(sender, "errors.player-not-found", args[1]);
            return;
        }

        if (!war.isCitizenParticipant(citizen)) {
            United.messenger().send(sender, "admin.war-lives.not-participant", citizen.getName(), war.getCleanTitle());
            return;
        }

        var currentLives = WarMetaDataManager.instance().getWarLives(citizen, war);

        if (args.length == 2) {
            United.messenger().send(sender, "admin.war-lives.show", citizen.getName(), String.valueOf(currentLives), war.getCleanTitle());
            return;
        }

        int newLives;
        try {
            newLives = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            newLives = -1;
        }
        if (newLives < 0) {
            United.messenger().send(sender, "admin.war-lives.invalid-value", args[2]);
            return;
        }

        WarMetaDataManager.instance().setWarLives(citizen, war, newLives);

        United.logger().info(String.format("%s set %s's war lives in '%s' from %d to %d.", sender.getName(), citizen.getName(), war.getTitle(),
                currentLives, newLives), "UnitedWars");
        United.messenger().send(sender, "admin.war-lives.set-success", citizen.getName(), war.getCleanTitle(), String.valueOf(currentLives),
                String.valueOf(newLives));

        var player = Bukkit.getPlayer(citizen.getUuid());
        if (player == null)
            return;

        if (newLives == 0)
            SiegeManager.instance().removePlayerFromSiegeChunks(player, war);

        if (!player.equals(sender))
            United.messenger().send(player, "player.war.war-lives.admin-set", war.getCleanTitle(), String.valueOf(newLives));
    }

}
