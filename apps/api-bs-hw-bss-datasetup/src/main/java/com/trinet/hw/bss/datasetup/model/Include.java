package com.trinet.hw.bss.datasetup.model;

/** Related data the plan reads add to each plan, one read per table for the whole page. */
public final class Include {

    private Include() {}

    public enum Plan { CARRIER, REGIONS, BASE_MAPPING, NAME_HISTORY }
}
