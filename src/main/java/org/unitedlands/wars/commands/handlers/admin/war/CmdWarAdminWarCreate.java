package org.unitedlands.wars.commands.handlers.admin.war;

import java.util.List;
import java.util.Map;
import java.util.Random;

import org.bukkit.command.CommandSender;
import org.unitedlands.annotations.UnitedSubCommand;
import org.unitedlands.registrars.command.UnitedCommandExecutor;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.wargoal.WarGoalClaimDispute;
import org.unitedlands.wars.classes.wargoal.WarGoalConquest;
import org.unitedlands.wars.classes.wargoal.WarGoalRevolt;
import org.unitedlands.wars.classes.wargoal.WarGoalSkirmish;
import org.unitedlands.wars.classes.wargoal.WarGoalSubjugation;
import org.unitedlands.wars.managers.WarManager;
import org.unitedlands.wars.managers.WarRegistry;
import org.unitedlands.wars.managers.WarValidator;
import org.unitedlands.wars.managers.WarValidator.DeclarationChecks;

@UnitedSubCommand(
    parent = CmdWarAdminWar.class,
    name = "create",
    description = "Creates a new war",
    usage = "/uwa war create <war_goal> <attacker> <target> [title]",
    catchAll = true
)
public class CmdWarAdminWarCreate implements UnitedCommandExecutor {

    private enum GeopolType { SETTLEMENT, COUNTRY, REGION }

    private record Sides(GeopolType declarer, GeopolType target) { }

    private static final Map<String, Sides> GOAL_SIDES = Map.of(
        WarGoalSkirmish.ID,      new Sides(GeopolType.SETTLEMENT, GeopolType.SETTLEMENT),
        WarGoalRevolt.ID,        new Sides(GeopolType.SETTLEMENT, GeopolType.REGION),
        WarGoalConquest.ID,      new Sides(GeopolType.COUNTRY,    GeopolType.REGION),
        WarGoalClaimDispute.ID,  new Sides(GeopolType.COUNTRY,    GeopolType.REGION),
        WarGoalSubjugation.ID,   new Sides(GeopolType.COUNTRY,    GeopolType.SETTLEMENT)
    );

    @Override
    public List<String> handleTab(CommandSender sender, String[] args) {
        if (args.length == 1)
            return WarRegistry.instance().getWarGoalIds();

        var sides = GOAL_SIDES.get(args[0]);
        if (sides == null)
            return null;

        return switch (args.length) {
            case 2 -> getNames(sides.declarer());
            case 3 -> getNames(sides.target());
            default -> null;
        };
    }

    @Override
    public void handleCommand(CommandSender sender, String[] args) {

        if (args.length < 3) {
            sendUsage(sender);
            return;
        }

        var warGoal = WarRegistry.instance().getWarGoal(args[0]);
        var sides = GOAL_SIDES.get(args[0]);
        if (warGoal == null || sides == null) {
            United.messenger().send(sender, "errors.invalid-war-goal", args[0]);
            return;
        }

        var declarer = resolve(sides.declarer(), args[1]);
        if (declarer == null) {
            United.messenger().send(sender, "admin.war.create.wrong-type", args[1], sides.declarer().name().toLowerCase());
            return;
        }

        var target = resolve(sides.target(), args[2]);
        if (target == null) {
            United.messenger().send(sender, "admin.war.create.wrong-type", args[2], sides.target().name().toLowerCase());
            return;
        }

        var validationResult = WarValidator.instance().validateDeclaration(warGoal, declarer, target, DeclarationChecks.forAdmin());
        if (!validationResult.valid()) {
            United.messenger().send(sender, "admin.war.create.validation-error", validationResult.message());
            return;
        }

        String title;
        if (args.length >= 4) {
            title = args[3];
            if (!WarRegistry.instance().isValidWarTitle(title)) {
                United.messenger().send(sender, "player.war.declare.title-invalid");
                return;
            }
            if (!WarRegistry.instance().isWarTitleAvailable(title, null)) {
                United.messenger().send(sender, "player.war.declare.title-in-use", title);
                return;
            }
        } else {
            var random = new Random();
            do {
                title = "Unnamed_War_" + random.nextInt(10000, 99999);
            } while (!WarRegistry.instance().isWarTitleAvailable(title, null));
        }

        String description = "Lorem ipsum dolor sit amet, consetetur sadipscing elitr, sed diam nonumy eirmod tempor invidunt ut labore et dolore magna aliquyam erat, sed diam voluptua.";

        War war = War.create(warGoal, declarer, target, title, description);
        if (war == null) {
            United.messenger().send(sender, "admin.war.create.validation-error", United.messenger().get("errors.war-setup-failed"));
            return;
        }

        var registrationResult = WarManager.instance().registerWar(war);
        if (!registrationResult.valid()) {
            United.messenger().send(sender, "admin.war.create.cancelled", registrationResult.message());
            return;
        }

        United.messenger().send(sender, "admin.war.create.success", war.getSafeTitle());
    }

    private GeopolObject resolve(GeopolType type, String name) {
        var data = UnitedLandsDataManager.instance();
        return switch (type) {
            case SETTLEMENT -> data.getSettlement(name);
            case COUNTRY -> data.getCountry(name);
            case REGION -> data.getRegion(name);
        };
    }

    private List<String> getNames(GeopolType type) {
        var data = UnitedLandsDataManager.instance();
        return switch (type) {
            case SETTLEMENT -> data.getSettlementNames();
            case COUNTRY -> data.getCountryNames();
            case REGION -> data.getRegionNames();
        };
    }

}
