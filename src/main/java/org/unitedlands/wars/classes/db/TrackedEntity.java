package org.unitedlands.wars.classes.db;

public interface TrackedEntity {

    boolean stateChanged();

    void setStateChanged(boolean stateChanged);

    boolean needsInsert();

    void setNeedsInsert(boolean needsInsert);

}
