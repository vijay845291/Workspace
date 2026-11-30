package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dao.BenefitTypeDao;
import com.trinet.hw.bss.datasetup.model.BenefitType;
import com.trinet.hw.bss.datasetup.repository.BenefitTypeRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BenefitTypeDaoImpl implements BenefitTypeDao {

    private final BenefitTypeRepository benefitTypes;

    @Override
    public List<BenefitType> findAll() {
        return benefitTypes.findAll();
    }

    @Override
    public List<String> addMissing(List<BplPayload.BenefitType> types) {
        var existing = benefitTypes.codes();
        var missing = types.stream().filter(t -> !existing.contains(t.code())).toList();
        missing.forEach(t -> benefitTypes.insert(t.code(), t.name(), null));
        return missing.stream().map(BplPayload.BenefitType::code).toList();
    }

    @Override
    public Map<String, String> resolution() {
        return benefitTypes.resolution();
    }

    @Override
    public boolean exists(String code) {
        return benefitTypes.exists(code);
    }

    @Override
    public Optional<String> mappedOf(String code) {
        return benefitTypes.mappedOf(code);
    }

    @Override
    public boolean isMappingTarget(String code) {
        return benefitTypes.isMappingTarget(code);
    }

    @Override
    public void create(String code, String name, Integer displaySequence) {
        benefitTypes.insert(code, name, displaySequence);
    }

    @Override
    public void setMapping(String code, String target) {
        benefitTypes.setMapping(code, target);
    }
}
