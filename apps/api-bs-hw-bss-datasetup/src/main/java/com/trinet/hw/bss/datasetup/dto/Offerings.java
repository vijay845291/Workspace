package com.trinet.hw.bss.datasetup.dto;

import java.util.List;

/** The home page (PRD FR-46): the tiles of one plan year and the plan years to choose from, oldest first. */
public record Offerings(int planYear, List<Integer> availableYears, Integer defaultYear, List<LiveOfferingTile> tiles) {}
