package org.unitedlands.wars.commands.handlers.admin;

import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.commands.CmdWarAdmin;
import org.unitedlands.wars.managers.WarImmunityManager;

@UnitedSubCommand(
    parent = CmdWarAdmin.class,
    name = "immunity",
    description = "Shows, sets or clears the war immunity of a country or settlement",
    usage = "/uwa immunity <country|settlement> [clear|set <minutes>]",
    catchAll = true
)
public class CmdWarAdminImmunity implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        return switch (args.length) {
            case 1 -> {
                var options = UnitedLandsDataManager.instance().getCountryNames();
                options.addAll(UnitedLandsDataManager.instance().getSettlementNames());
                yield options;
            }
            case 2 -> List.of("clear", "set");
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length < 1 || args.length > 3) {
            sendUsage(sender);
            return;
        }

        var target = UnitedLandsDataManager.instance().getGeopolObject(args[0]);
        if (!(target instanceof Country) && !(target instanceof Settlement)) {
            United.messenger().send(sender, "errors.object-not-found", args[0]);
            return;
        }

        var immunityManager = WarImmunityManager.instance();

        if (args.length == 1) {
            if (immunityManager.hasImmunity(target)) {
                var remaining = immunityManager.getImmunityExpiry(target) - System.currentTimeMillis();
                United.messenger().send(sender, "admin.immunity.show", target.getCleanName(), United.formatter().formatDuration(remaining));
            } else {
                United.messenger().send(sender, "admin.immunity.none", target.getCleanName());
            }
            return;
        }

        if (args[1].equalsIgnoreCase("clear") && args.length == 2) {
            if (!immunityManager.clearImmunity(target)) {
                United.messenger().send(sender, "admin.immunity.none", target.getCleanName());
                return;
            }
            United.logger().info(String.format("%s cleared the war immunity of %s.", sender.getName(), target.getName()), "UnitedWars");
            United.messenger().send(sender, "admin.immunity.cleared", target.getCleanName());
            return;
        }

        if (args[1].equalsIgnoreCase("set") && args.length == 3) {
            long minutes;
            try {
                minutes = Long.parseLong(args[2]);
            } catch (NumberFormatException ex) {
                minutes = -1;
            }
            if (minutes < 1) {
                United.messenger().send(sender, "admin.immunity.invalid-value", args[2]);
                return;
            }

            immunityManager.setImmunity(target, System.currentTimeMillis() + minutes * 60_000L);
            United.logger().info(String.format("%s set the war immunity of %s to %d minute(s).", sender.getName(), target.getName(), minutes),
                    "UnitedWars");
            United.messenger().send(sender, "admin.immunity.set", target.getCleanName(), United.formatter().formatDuration(minutes * 60_000L));
            return;
        }

        sendUsage(sender);
    }

}
