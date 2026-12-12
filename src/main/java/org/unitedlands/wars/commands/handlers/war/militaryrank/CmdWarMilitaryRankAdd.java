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
    name = "add",
    description = "Assigns a military rank to a member of your country or settlement",
    usage = "/war militaryrank add <player> <rank>",
    playerOnly = true,
    catchAll = true
)
public class CmdWarMilitaryRankAdd implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player))
            return null;
        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null || !citizen.hasSettlement())
            return null;
        return switch (args.length) {
            case 1 -> MilitaryRankManager.instance().getScopeMembers(citizen).stream().map(Citizen::getName).toList();
            case 2 -> MilitaryRankManager.instance().getAssignableRanks();
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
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

        var rank = args[1];
        if (!MilitaryRankManager.instance().isAssignableRank(rank)) {
            United.messenger().send(sender, "player.military-rank.unknown-rank", rank);
            return;
        }

        if (MilitaryRankManager.instance().getMilitaryRank(targetCitizen).equals(rank)) {
            United.messenger().send(sender, "player.military-rank.already-owned", targetCitizen.getName(), rank);
            return;
        }

        var uniqueHolder = MilitaryRankManager.instance().getUniqueRankHolder(targetCitizen, rank);
        if (uniqueHolder != null) {
            United.messenger().send(sender, "player.military-rank.unique-taken", rank, uniqueHolder.getName());
            return;
        }

        MilitaryRankManager.instance().setMilitaryRank(targetCitizen, rank);

        United.messenger().send(sender, "player.military-rank.add-success", rank, targetCitizen.getName());

        var targetPlayer = Bukkit.getPlayer(targetCitizen.getUuid());
        if (targetPlayer != null && !targetPlayer.equals(player))
            United.messenger().send(targetPlayer, "player.military-rank.received", rank);
    }

}
