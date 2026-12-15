package org.unitedlands.wars.commands.handlers.admin.faction;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarValidator;

@UnitedSubCommand(
    parent = CmdWarAdminFaction.class,
    name = "add",
    description = "Adds a country or settlement to a war faction without an invitation",
    usage = "/uwa faction add <faction> <country|settlement>",
    catchAll = true
)
public class CmdWarAdminFactionAdd implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> WarRegistry.instance().getWarFactionNames();
            case 2 -> {
                var options = UnitedLandsDataManager.instance().getCountryNames();
                options.addAll(UnitedLandsDataManager.instance().getSettlementNames());
                yield options;
            }
            default -> null;
        };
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

        var joiner = UnitedLandsDataManager.instance().getGeopolObject(args[1]);
        if (joiner == null) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        var result = WarValidator.instance().validateInvite(faction, joiner, true);
        if (!result.valid()) {
            United.messenger().send(sender, "admin.faction.add.validation-error", result.message());
            return;
        }

        var war = faction.getWar();
        war.getWarGoal().joinWar(joiner, faction);

        United.logger().info(String.format("%s added %s to faction '%s' in war '%s'.", sender.getName(), joiner.getName(), faction.getName(),
                war.getTitle()), "UnitedWars");
        United.messenger().send(sender, "admin.faction.add.success", joiner.getCleanName(), faction.getCleanName());
        United.messenger().broadcast("player.invite.joined", joiner.getDisplayName(), faction.getColoredName(), war.getCleanTitle());
    }

}
