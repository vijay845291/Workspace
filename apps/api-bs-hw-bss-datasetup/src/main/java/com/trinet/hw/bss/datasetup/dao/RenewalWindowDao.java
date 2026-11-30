package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import java.util.List;
import java.util.Optional;

/** Renewal windows. Returned windows are managed: changes made inside the caller's transaction are saved when it commits. */
public interface RenewalWindowDao {

    List<RenewalWindow> findAll();

    Optional<RenewalWindow> findById(Long id);

    Optional<RenewalWindow> findByScope(String exchange, String quarter, Integer planYear);

    RenewalWindow create(RenewalWindow window);
}
