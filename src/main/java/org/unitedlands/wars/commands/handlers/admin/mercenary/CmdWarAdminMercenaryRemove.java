package org.unitedlands.wars.commands.handlers.admin.mercenary;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.MercenaryManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminMercenary.class,
    name = "remove",
    description = "Removes a mercenary from a war",
    usage = "/uwa mercenary remove <faction> <player>",
    catchAll = true
)

public class CmdWarAdminMercenaryRemove implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        switch (args.length) {
            case 1:
                return WarRegistry.instance().getWarFactionNames();
            case 2:
                var faction = WarRegistry.instance().getWarFaction(args[0]);
                if (faction == null)
                    return null;
                return faction.getMercenaries().stream().map(Citizen::getName).toList();
            default:
                return null;
        }
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length != 2) {
            sendUsage(sender);
            return;
        }

        var faction = WarRegistry.instance().getWarFaction(args[0]);
        if (faction == null) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var citizen = UnitedLandsDataManager.instance().getCitizen(args[1]);
        if (citizen == null) {
            United.messenger().send(sender, "errors.player-not-found", args[1]);
            return;
        }

        if (!faction.getMercenaries().contains(citizen)) {
            United.messenger().send(sender, "admin.mercenary.remove.not-mercenary");
            return;
        }

        MercenaryManager.instance().removeMercenary(faction, citizen);

        United.messenger().send(sender, "admin.mercenary.remove.success", citizen.getName(), faction.getCleanName());
    }

}
