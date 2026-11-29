package org.unitedlands.wars.commands.handlers.war;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.unitedlands.UnitedLib;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.utils.United;
import org.unitedlands.wars.UnitedWars;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.commands.CmdWar;
import org.unitedlands.wars.managers.WarManager;

@UnitedSubCommand(
    parent = CmdWar.class, 
    name = "createnpc", 
    description = "Creates an npc for a war", 
    usage = "/war createnpc <war> <faction>", 
    catchAll = true, 
    playerOnly = true,
    permission = "united.wars.admin"
)
public class CmdWarCreateNpc implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player))
            return null;
        if (args.length == 1)
            return WarManager.instance().getActivePlayerWars(player).stream().map(War::getTitle).toList();
        if (args.length == 2) {
            var war = WarManager.instance().getWar(args[0]);
            if (war != null)
                return war.getWarFactions().stream().map(WarFaction::getName).toList();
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
        var war = WarManager.instance().getWar(args[0]);
        if (war == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }
        if (!war.isActive()) {
            United.messenger().send(sender, "admin.npc.war-not-active");
            return;
        }

        var faction = WarManager.instance().getWarFaction(args[1]);
        if (faction == null || !war.equals(faction.getWar())) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        var newMobId = UnitedLib.getInstance().getMobFactory().createMobAtLocation("TownGuard", player.getLocation(), 1, faction.getUuid().toString());
        var entity = newMobId != null ? Bukkit.getServer().getEntity(newMobId) : null;
        if (entity == null) {
            United.messenger().send(sender, "errors.generic");
            return;
        }

        UnitedLib.getInstance().getMobFactory().setName(newMobId, "Town Guard (" + faction.getColoredName() + ")");

        var pbc = entity.getPersistentDataContainer();
        pbc.set(new NamespacedKey(UnitedWars.instance(), "npc"), PersistentDataType.BOOLEAN, true);
        pbc.set(new NamespacedKey(UnitedWars.instance(), "rank"), PersistentDataType.STRING, "soldier");
        pbc.set(new NamespacedKey(UnitedWars.instance(), "faction"), PersistentDataType.STRING, faction.getUuid().toString());
        pbc.set(new NamespacedKey(UnitedWars.instance(), "war"), PersistentDataType.STRING, faction.getWar().getUuid().toString());
    }

}
