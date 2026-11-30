package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.DatesRequest;
import com.trinet.hw.bss.datasetup.dto.WindowRequest;
import com.trinet.hw.bss.datasetup.dto.WindowView;
import java.util.List;

/** FR-RW-01..06 — renewal windows. */
public interface RenewalWindowService {

    List<WindowView> list();

    WindowView create(WindowRequest req);

    /** FR-RW-04: only dates change; setups already created are not affected. */
    WindowView changeDates(Long id, DatesRequest req);
}
