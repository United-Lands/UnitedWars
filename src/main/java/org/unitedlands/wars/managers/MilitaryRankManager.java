package org.unitedlands.wars.managers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.entity.Player;
import org.unitedlands.unitedlands.classes.Citizen;
import org.unitedlands.unitedlands.classes.Country;
import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.unitedlands.classes.Settlement;
import org.unitedlands.unitedlands.classes.metadata.StringMetaDataField;
import org.unitedlands.unitedlands.managers.UnitedLandsDataManager;
import org.unitedlands.utils.United;
import org.unitedlands.wars.classes.config.UnitedWarsConfig;
import org.unitedlands.wars.classes.war.WarFactionRole;
import org.unitedlands.wars.classes.wargoal.WarGoalRevolt;

public class MilitaryRankManager {

    private static MilitaryRankManager instance;

    public static final String DEFAULT_RANK = "default";

    private static final String RANK_KEY = "unitedwars_military_rank";
    private static final String SCOPE_KEY = "unitedwars_military_rank_scope";

    public static MilitaryRankManager instance() {
        return instance;
    }

    public MilitaryRankManager() {
        instance = this;
    }

    public String getMilitaryRank(Citizen citizen) {
        var rank = getStoredRank(citizen);
        if (rank == null || !UnitedWarsConfig.get().militaryRanks().has(rank))
            return DEFAULT_RANK;
        return rank;
    }

    public boolean hasMilitaryRank(Citizen citizen) {
        return !getMilitaryRank(citizen).equals(DEFAULT_RANK);
    }

    public void setMilitaryRank(Citizen citizen, String rank) {
        citizen.addMetadata(new StringMetaDataField(RANK_KEY, rank, "Military Rank", true));
        citizen.addMetadata(new StringMetaDataField(SCOPE_KEY, getScopeId(citizen), "Military Rank Scope", false));
        citizen.save();
    }

    public void removeMilitaryRank(Citizen citizen) {
        if (!citizen.hasMetadata(RANK_KEY) && !citizen.hasMetadata(SCOPE_KEY))
            return;
        citizen.removeMetadata(RANK_KEY);
        citizen.removeMetadata(SCOPE_KEY);
        citizen.save();
    }

    public List<String> getAssignableRanks() {
        return UnitedWarsConfig.get().militaryRanks().keys().stream()
                .filter(rank -> !rank.equals(DEFAULT_RANK))
                .collect(Collectors.toList());
    }

    public boolean isAssignableRank(String rank) {
        return !rank.equals(DEFAULT_RANK) && UnitedWarsConfig.get().militaryRanks().has(rank);
    }

    public GeopolObject getAuthority(Citizen citizen) {
        var settlement = citizen.getSettlement();
        if (settlement == null)
            return null;
        var country = settlement.getCountry();
        if (country == null || isRebelSettlement(settlement))
            return settlement;
        return country;
    }

    public boolean isRebelSettlement(Settlement settlement) {
        return WarRegistry.instance().getWars().stream()
                .filter(w -> !Boolean.TRUE.equals(w.hasEnded()) && w.getWarGoal() instanceof WarGoalRevolt)
                .map(w -> w.getWarFaction(WarFactionRole.ATTACKER))
                .anyMatch(f -> f != null && f.hasSettlement(settlement));
    }

    public Set<Citizen> getScopeMembers(Citizen citizen) {
        var authority = getAuthority(citizen);
        if (authority instanceof Settlement settlement)
            return settlement.getCitizens();
        if (authority instanceof Country country) {
            Set<Citizen> members = new HashSet<>();
            for (var settlement : country.getSettlements()) {
                if (!isRebelSettlement(settlement))
                    members.addAll(settlement.getCitizens());
            }
            return members;
        }
        return Set.of();
    }

    public boolean shareScope(Citizen citizen, Citizen other) {
        var authority = getAuthority(citizen);
        return authority != null && authority.equals(getAuthority(other));
    }

    public Citizen getUniqueRankHolder(Citizen target, String rank) {
        var rankSettings = UnitedWarsConfig.get().militaryRanks().get(rank);
        if (rankSettings == null || !rankSettings.unique())
            return null;
        for (var citizen : getScopeMembers(target)) {
            if (!citizen.equals(target) && getMilitaryRank(citizen).equals(rank))
                return citizen;
        }
        return null;
    }

    public void validateMilitaryRank(Player player) {
        var citizen = UnitedLandsDataManager.instance().getCitizen(player);
        if (citizen == null) {
            United.logger().error("Couldn't find citizen data for " + player.getName(), "UnitedWars");
            return;
        }
        validateMilitaryRank(citizen);
    }

    public void validateMilitaryRank(Citizen citizen) {
        if (!citizen.hasMetadata(RANK_KEY) && !citizen.hasMetadata(SCOPE_KEY))
            return;
        if (hasMilitaryRank(citizen))
            return;

        var rankMeta = citizen.getMetadata(RANK_KEY);
        var storedRank = rankMeta != null && rankMeta.getValue() != null ? rankMeta.getValue().toString() : null;
        removeMilitaryRank(citizen);

        var player = citizen.getPlayer();
        if (storedRank != null && player != null && player.isOnline())
            United.messenger().send(player, "player.military-rank.lost", storedRank);
    }

    public void revokeMilitaryRanks(Settlement settlement) {
        for (var citizen : new ArrayList<>(settlement.getCitizens())) {
            var rank = getMilitaryRank(citizen);
            removeMilitaryRank(citizen);
            var player = citizen.getPlayer();
            if (!rank.equals(DEFAULT_RANK) && player != null && player.isOnline())
                United.messenger().send(player, "player.military-rank.lost", rank);
        }
    }

    public void validateMilitaryRanks(Settlement settlement) {
        for (var citizen : new ArrayList<>(settlement.getCitizens()))
            validateMilitaryRank(citizen);
    }

    private String getStoredRank(Citizen citizen) {
        var rankMeta = citizen.getMetadata(RANK_KEY);
        if (rankMeta == null || rankMeta.getValue() == null)
            return null;
        if (!citizen.hasSettlement())
            return null;
        if (!getStoredScopeId(citizen).equals(getScopeId(citizen)))
            return null;
        return rankMeta.getValue().toString();
    }

    private String getStoredScopeId(Citizen citizen) {
        var scopeMeta = citizen.getMetadata(SCOPE_KEY);
        if (scopeMeta == null || scopeMeta.getValue() == null)
            return "";
        return scopeMeta.getValue().toString();
    }

    private String getScopeId(Citizen citizen) {
        var country = citizen.getCountry();
        if (country != null)
            return country.getUuid().toString();
        var settlement = citizen.getSettlement();
        return settlement != null ? settlement.getUuid().toString() : "";
    }

}
