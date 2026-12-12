package org.unitedlands.wars.commands.handlers.war.militaryrank;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarMilitaryRank.class,
    name = "remove",
    description = "Removes the military rank of a member of your country or settlement",
    usage = "/war militaryrank remove <player>",
    playerOnly = true,
    catchAll = true
)
public class CmdWarMilitaryRankRemove implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player))
            return null;
        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null || !citizen.hasSettlement())
            return null;
        if (args.length == 1)
            return MilitaryRankManager.instance().getScopeMembers(citizen).stream()
                    .filter(c -> !MilitaryRankManager.instance().getMilitaryRank(c).equals(MilitaryRankManager.DEFAULT_RANK))
                    .map(Citizen::getName)
                    .toList();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 1) {
            sendUsage(sender);
            return;
        }

        var player = (Player) sender;

        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null) {
            United.messenger().send(sender, "errors.no-citizen-data");
            return;
        }

        if (!citizen.hasSettlement()) {
            United.messenger().send(sender, "player.military-rank.not-in-settlement");
            return;
        }

        if (!CmdWarMilitaryRank.canManageMilitaryRanks(citizen)) {
            United.messenger().send(sender, "player.military-rank.no-permission");
            return;
        }

        var targetCitizen = UnitedLandsDataManager.instance().getCitizen(args[0]);
        if (targetCitizen == null) {
            United.messenger().send(sender, "errors.player-not-found", args[0]);
            return;
        }

        if (WarRegistry.instance().isCitizenInActiveWar(targetCitizen)) {
            United.messenger().send(sender, "player.military-rank.in-active-war", targetCitizen.getName());
            return;
        }

        if (!MilitaryRankManager.instance().shareScope(citizen, targetCitizen)) {
            var scope = citizen.hasCountry() ? citizen.getCountry().getCleanName() : citizen.getSettlement().getCleanName();
            United.messenger().send(sender, "player.military-rank.target-not-member", targetCitizen.getName(), scope);
            return;
        }

        var rank = MilitaryRankManager.instance().getMilitaryRank(targetCitizen);
        if (rank.equals(MilitaryRankManager.DEFAULT_RANK)) {
            United.messenger().send(sender, "player.military-rank.no-rank", targetCitizen.getName());
            return;
        }

        MilitaryRankManager.instance().removeMilitaryRank(targetCitizen);

        United.messenger().send(sender, "player.military-rank.remove-success", rank, targetCitizen.getName());

        var targetPlayer = Bukkit.getPlayer(targetCitizen.getUuid());
        if (targetPlayer != null && !targetPlayer.equals(player))
            United.messenger().send(targetPlayer, "player.military-rank.lost", rank);
    }

}
