package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RenewalWindowRepository extends JpaRepository<RenewalWindow, Long> {

    Optional<RenewalWindow> findByExchangeCodeAndOpenEnrollmentQuarterAndPlanYear(String exchange, String quarter, Integer planYear);
}
