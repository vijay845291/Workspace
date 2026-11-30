package com.trinet.hw.bss.datasetup.dao.impl;

import static com.trinet.hw.bss.datasetup.util.EffectiveDates.OPEN_END;

import com.trinet.hw.bss.datasetup.dao.ConfigResourceDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Child;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Ref;
import com.trinet.hw.bss.datasetup.repository.ConfigResourceRepository;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ConfigResourceDaoImpl implements ConfigResourceDao {

    private final ConfigResourceRepository rows;

    @Override
    public List<Map<String, Object>> list(ResourceDef def, LocalDate on) {
        return rows.list(def, on);
    }

    @Override
    public List<Map<String, Object>> listForCohort(ResourceDef def, Long cohortId, LocalDate on) {
        return rows.listForCohort(def, cohortId, on);
    }

    @Override
    public Optional<Map<String, Object>> find(ResourceDef def, Long id) {
        return rows.find(def, id);
    }

    @Override
    public long create(ResourceDef def, Map<String, Object> values, LocalDate start) {
        return rows.insert(def, def.dated() ? fromStart(values, start) : values);
    }

    @Override
    public long newVersion(ResourceDef def, Long id, Map<String, Object> values, LocalDate start) {
        endBefore(def, id, start);
        return rows.insert(def, fromStart(values, start));
    }

    @Override
    public void update(ResourceDef def, Long id, Map<String, Object> changes) {
        rows.update(def, id, changes);
    }

    @Override
    public void endBefore(ResourceDef def, Long id, LocalDate start) {
        rows.end(def, id, EffectiveDates.endBefore(start));
    }

    @Override
    public void delete(ResourceDef def, Long id) {
        rows.delete(def, id);
    }

    @Override
    public List<Long> childIds(Child child, Long parentId, LocalDate inEffectFrom) {
        return rows.childIds(child, parentId, inEffectFrom);
    }

    @Override
    public boolean referenceExists(Ref ref, Object value, boolean dated, LocalDate on) {
        return rows.referenceExists(ref, value, dated, on);
    }

    @Override
    public ResourceDef.Ctx validationContext(SetupRequest setup) {
        return rows.validationContext(setup);
    }

    private static Map<String, Object> fromStart(Map<String, Object> values, LocalDate start) {
        var row = new LinkedHashMap<>(values);
        row.put("effective_date", start);
        row.put("end_date", OPEN_END);
        return row;
    }
}
