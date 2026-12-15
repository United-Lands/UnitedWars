package org.unitedlands.wars.events;

import org.unitedlands.unitedlands.classes.GeopolObject;
import org.unitedlands.wars.classes.war.War;
import org.unitedlands.wars.classes.war.WarFaction;

public class WarJoinEvent extends WarEvent {

    private final GeopolObject joiner;
    private final WarFaction faction;

    public WarJoinEvent(War war, GeopolObject joiner, WarFaction faction) {
        super(war);
        this.joiner = joiner;
        this.faction = faction;
    }

    public GeopolObject getJoiner() {
        return joiner;
    }

    public WarFaction getFaction() {
        return faction;
    }

}
