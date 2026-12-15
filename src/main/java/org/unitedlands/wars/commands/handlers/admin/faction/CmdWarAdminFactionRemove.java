package org.unitedlands.wars.commands.handlers.admin.faction;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.WarFaction;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;

@UnitedSubCommand(
    parent = CmdWarAdminFaction.class,
    name = "remove",
    description = "Removes a country or settlement from a war faction",
    usage = "/uwa faction remove <faction> <country|settlement>",
    catchAll = true
)
public class CmdWarAdminFactionRemove implements UnitedCommandExecutor {

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarFactionNames();

        if (args.length == 2) {
            var faction = WarRegistry.instance().getWarFaction(args[0]);
            if (faction == null)
                return null;
            List<String> members = new ArrayList<>();
            faction.getCountries().stream().filter(c -> !c.getUuid().equals(faction.getFactionLeaderId())).forEach(c -> members.add(c.getName()));
            faction.getSettlements().stream().filter(s -> !s.getUuid().equals(faction.getFactionLeaderId())).forEach(s -> members.add(s.getName()));
            return members;
        }

        return null;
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

        var member = UnitedLandsDataManager.instance().getGeopolObject(args[1]);
        if (member == null) {
            United.messenger().send(sender, "errors.object-not-found", args[1]);
            return;
        }

        if (!isDirectMember(faction, member)) {
            United.messenger().send(sender, "admin.faction.remove.not-member", member.getCleanName(), faction.getCleanName());
            return;
        }

        if (member.getUuid().equals(faction.getFactionLeaderId())) {
            United.messenger().send(sender, "admin.faction.remove.is-leader", member.getCleanName(), faction.getCleanName());
            return;
        }

        var war = faction.getWar();
        var warEnded = WarManager.instance().removeParticipant(war, member);

        United.logger().info(String.format("%s removed %s from faction '%s' in war '%s'.", sender.getName(), member.getName(), faction.getName(),
                war.getTitle()), "UnitedWars");
        United.messenger().send(sender, "admin.faction.remove.success", member.getCleanName(), faction.getCleanName());
        if (warEnded)
            United.messenger().send(sender, "admin.faction.remove.war-ended", war.getCleanTitle());
    }

    private boolean isDirectMember(WarFaction faction, GeopolObject member) {
        if (member instanceof Country country)
            return faction.hasCountry(country);
        if (member instanceof Settlement settlement)
            return faction.hasSettlement(settlement);
        return false;
    }

}
