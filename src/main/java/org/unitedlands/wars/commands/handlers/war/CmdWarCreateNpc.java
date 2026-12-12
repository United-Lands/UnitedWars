package org.unitedlands.wars.commands.handlers.war;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.unitedlands.UnitedLib;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.MilitaryRankManager;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.classes.war.WarNpc;
import org.unitedlands.wars.commands.CmdWar;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWar.class, 
    name = "createnpc", 
    description = "Creates an npc for a war", 
    usage = "/war createnpc <war> <faction> [rank]", 
    catchAll = true, 
    playerOnly = true,
    permission = "united.wars.admin"
)
public class CmdWarCreateNpc implements UnitedCommandExecutor {

    private static final String DEFAULT_NPC_RANK = "soldier";

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player))
            return null;
        if (args.length == 1)
            return WarRegistry.instance().getActivePlayerWars(player).stream().map(War::getTitle).toList();
        if (args.length == 2) {
            var war = WarRegistry.instance().getWar(args[0]);
            if (war != null)
                return war.getWarFactions().stream().map(WarFaction::getName).toList();
        }
        if (args.length == 3)
            return MilitaryRankManager.instance().getAssignableRanks();
        return null;
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length < 2 || args.length > 3) {
            sendUsage(sender);
            return;
        }

        var player = (Player) sender;
        var war = WarRegistry.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }
        if (!war.isActive()) {
            United.messenger().send(sender, "admin.npc.war-not-active");
            return;
        }

        var faction = WarRegistry.instance().getWarFaction(args[1]);
        if (faction == null || !war.equals(faction.getWar())) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        var rank = args.length == 3 ? args[2] : DEFAULT_NPC_RANK;
        if (!MilitaryRankManager.instance().isAssignableRank(rank)) {
            United.messenger().send(sender, "admin.npc.unknown-rank", rank);
            return;
        }

        var newMobId = UnitedLib.getInstance().getMobFactory().createMobAtLocation("TownGuard", player.getLocation(), 1, faction.getUuid().toString());
        var entity = newMobId != null ? Bukkit.getServer().getEntity(newMobId) : null;
        if (entity == null) {
            United.messenger().send(sender, "errors.generic");
            return;
        }

        UnitedLib.getInstance().getMobFactory().setName(newMobId, "Town Guard (" + faction.getColoredName() + ")");

        WarNpc.tag(entity, faction, rank);
    }

}
