package org.unitedlands.wars.commands.handlers.war.mercenary;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.MercenaryManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarMercenary.class,
    name = "remove",
    description = "Removes a mercenary from a war faction",
    usage = "/war mercenary remove <faction> <player>",
    catchAll = true
)
public class CmdWarMercenaryRemove implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return WarRegistry.instance().getLedFactionNames(sender);
        } else if (args.length == 2) {
            var faction = WarRegistry.instance().getWarFaction(args[0]);
            if (faction == null)
                return null;
            return faction.getMercenaries().stream().map(Citizen::getName).toList();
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

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        if (!faction.isFactionLeader(player.getUniqueId())) {
            United.messenger().send(sender, "player.faction.not-faction-leader");
            return;
        }

        var targetCitizen = UnitedLandsDataManager.instance().getCitizen(args[1]);
        if (targetCitizen == null) {
            United.messenger().send(sender, "errors.player-not-found", args[1]);
            return;
        }

        if (!faction.getMercenaries().contains(targetCitizen)) {
            United.messenger().send(sender, "player.mercenary.remove.not-mercenary");
            return;
        }

        MercenaryManager.instance().removeMercenary(faction, targetCitizen);

        United.messenger().send(sender, "player.mercenary.remove.success", targetCitizen.getName(), faction.getCleanName());

        var targetPlayer = Bukkit.getPlayer(targetCitizen.getUuid());
        if (targetPlayer != null)
            United.messenger().send(targetPlayer, "player.mercenary.remove.removed", faction.getCleanName(), faction.getWar().getCleanTitle());
    }

}
