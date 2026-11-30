package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.repository.CarrierRepository;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CarrierDaoImpl implements CarrierDao {

    private final CarrierRepository carriers;

    @Override
    public List<CarrierView> findAll(String bplCarrier, LocalDate nameOn) {
        return carriers.findAll(bplCarrier, nameOn);
    }

    @Override
    public Optional<CarrierView> findById(Long id, LocalDate nameOn) {
        return carriers.findById(id, nameOn);
    }

    @Override
    public List<CarrierView> usedByActivePlans(String quarter, LocalDate on, String bplCarrier) {
        return carriers.usedByActivePlans(quarter, on, bplCarrier);
    }

    @Override
    public Map<Long, Long> planCounts(String quarter, LocalDate on, boolean activeOnly) {
        return carriers.planCounts(quarter, on, activeOnly);
    }

    @Override
    public Map<Long, List<NameRow>> nameHistory(Collection<Long> carrierIds) {
        return carrierIds.isEmpty() ? Map.of() : carriers.nameHistory(carrierIds);
    }

    @Override
    public boolean nameTaken(String name, Long exceptId) {
        return carriers.nameTaken(name, exceptId);
    }

    @Override
    public long create(String name, String bplCarrier, String exclMedPlan, LocalDate nameFrom) {
        var id = carriers.insert(name, bplCarrier, exclMedPlan);
        carriers.insertName(id, name, nameFrom);
        return id;
    }

    @Override
    public void update(Long id, String name, String bplCarrier, String exclMedPlan) {
        carriers.update(id, name, bplCarrier, exclMedPlan);
    }

    @Override
    public void renameFrom(Long id, LocalDate start, String name) {
        if (carriers.renameFrom(id, start, name) == 0) {
            carriers.endNamesInEffect(id, start, EffectiveDates.endBefore(start));
            carriers.insertName(id, name, start);
        }
    }

    @Override
    public Map<String, Long> references(Long id) {
        return carriers.references(id);
    }

    @Override
    public void delete(Long id) {
        carriers.deleteNames(id);
        carriers.delete(id);
    }

    @Override
    public Map<Long, String> bplCarriersOf(Collection<Long> ids) {
        return ids.isEmpty() ? Map.of() : carriers.bplCarriersOf(ids);
    }

    @Override
    public List<Long> idsOf(String bplCarrier) {
        return carriers.idsOf(bplCarrier);
    }

    @Override
    public Map<String, List<Long>> idsByBplCarrier(Collection<String> bplCarriers) {
        return bplCarriers.isEmpty() ? Map.of() : carriers.idsByBplCarrier(bplCarriers);
    }

    @Override
    public Map<Long, CarrierRef> refsOn(Collection<Long> ids, LocalDate on) {
        return ids.isEmpty() ? Map.of() : carriers.refsOn(ids, on);
    }

    @Override
    public Map<String, List<CarrierRef>> refsByBplCarrier(Collection<String> bplCarriers) {
        return bplCarriers.isEmpty() ? Map.of() : carriers.refsByBplCarrier(bplCarriers);
    }

    @Override
    public List<Long> availableInState(Collection<Long> carrierIds, String state, LocalDate on) {
        return carrierIds.isEmpty() ? List.of() : carriers.availableInState(carrierIds, state, on);
    }

    @Override
    public List<AvailabilityView> availabilityOn(Long carrierId, LocalDate on) {
        return carriers.availabilityOn(carrierId, on);
    }

    @Override
    public Optional<AvailabilityView> findAvailability(Long carrierId, Long availabilityId) {
        return carriers.findAvailability(carrierId, availabilityId);
    }

    @Override
    public boolean availabilityInEffect(Long carrierId, String state, String postalCode, String county, LocalDate on) {
        return carriers.availabilityInEffect(carrierId, state, postalCode, county, on);
    }

    @Override
    public long addAvailability(Long carrierId, String state, String postalCode, String county, LocalDate from) {
        return carriers.insertAvailability(carrierId, state, postalCode, county, from);
    }

    @Override
    public void deleteAvailability(Long availabilityId) {
        carriers.deleteAvailability(availabilityId);
    }

    @Override
    public void endAvailability(Long availabilityId, LocalDate endDate) {
        carriers.endAvailability(availabilityId, endDate);
    }
}
