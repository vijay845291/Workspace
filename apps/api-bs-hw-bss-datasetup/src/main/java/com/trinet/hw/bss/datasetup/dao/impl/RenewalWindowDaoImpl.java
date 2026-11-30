package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.RenewalWindowDao;
import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import com.trinet.hw.bss.datasetup.repository.RenewalWindowRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RenewalWindowDaoImpl implements RenewalWindowDao {

    private final RenewalWindowRepository windows;

    @Override
    public List<RenewalWindow> findAll() {
        return windows.findAll();
    }

    @Override
    public Optional<RenewalWindow> findById(Long id) {
        return windows.findById(id);
    }

    @Override
    public Optional<RenewalWindow> findByScope(String exchange, String quarter, Integer planYear) {
        return windows.findByExchangeCodeAndOpenEnrollmentQuarterAndPlanYear(exchange, quarter, planYear);
    }

    @Override
    public RenewalWindow create(RenewalWindow window) {
        return windows.save(window);
    }
}
