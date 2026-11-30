package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.ConfigResourceDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.helper.ConfigResources;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Column;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Mode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generic CRUD for Phase 04 configuration with the effective-dated change rule (BR-03, TDD 8.1.5):
 * add → starts on the plan year start date · end → ends the day before it · change a row in effect → end it and insert
 * the new version (VERSIONED) or change it in place (IDENTITY) · rows created by this setup change or delete in place.
 */
@Service
@RequiredArgsConstructor
public class ConfigResourceServiceImpl implements ConfigResourceService {

    private final ConfigResourceDao rows;
    private final WorkflowService workflow;
    private final AuditService audit;
    private final Clock clock;

    // ---------- reads ----------

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String path, Long setupId) {
        var def = ConfigResources.byPath(path);
        var start = workflow.get(setupId).getPlanYearStartDate();
        return rows.list(def, start).stream().map(row -> view(def, row, start)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> get(String path, Long id) {
        var def = ConfigResources.byPath(path);
        return view(def, row(def, id), LocalDate.now(clock));
    }

    // ---------- writes ----------

    @Override
    @Transactional
    public Map<String, Object> create(String path, Long setupId, Map<String, Object> body) {
        var def = ConfigResources.byPath(path);
        var setup = workflow.requireEditable(setupId, Phase.P04);
        var start = setup.getPlanYearStartDate();
        var values = values(def, body, false);
        check(def, values, null, setup);
        var created = row(def, rows.create(def, values, start));
        audit.record(setupId, def.table(), created.get("id"), AuditAction.CREATE, null, created);
        return view(def, created, start);
    }

    @Override
    @Transactional
    public Map<String, Object> change(String path, Long id, Long setupId, Map<String, Object> body) {
        var def = ConfigResources.byPath(path);
        var setup = workflow.requireEditable(setupId, Phase.P04);
        var start = setup.getPlanYearStartDate();
        var current = row(def, id);
        requireCurrentVersion(current, body);
        requireInEffectOn(def, current, start);

        var changes = values(def, body, true);
        var merged = new LinkedHashMap<String, Object>();
        def.columns().forEach(c -> merged.put(c.name(), current.get(c.name())));
        merged.putAll(changes);
        check(def, merged, id, setup);

        if (def.mode() == Mode.VERSIONED && ((LocalDate) current.get("effective_date")).isBefore(start)) {
            var next = row(def, rows.newVersion(def, id, merged, start));
            audit.record(setupId, def.table(), id, AuditAction.UPDATE, current, next);
            return view(def, next, start);
        }
        rows.update(def, id, changes);
        var updated = row(def, id);
        audit.record(setupId, def.table(), id, AuditAction.UPDATE, current, updated);
        return view(def, updated, start);
    }

    @Override
    @Transactional
    public void end(String path, Long id, Long setupId) {
        var def = ConfigResources.byPath(path);
        if (!def.dated()) throw new ApiException(ErrorCode.INVALID_TRANSITION, def.path() + " rows have no dates; delete them instead");
        var setup = workflow.requireEditable(setupId, Phase.P04);
        requireInEffectOn(def, row(def, id), setup.getPlanYearStartDate());
        end(def, id, setup);
    }

    @Override
    @Transactional
    public void delete(String path, Long id, Long setupId) {
        var def = ConfigResources.byPath(path);
        var setup = workflow.requireEditable(setupId, Phase.P04);
        var current = row(def, id);
        if (def.dated() && ((LocalDate) current.get("effective_date")).isBefore(setup.getPlanYearStartDate())) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "This row is already in effect; end it instead of deleting it");
        }
        delete(def, id, setup);
    }

    @Override
    @Transactional
    public void remove(String path, Long id, Long setupId) {
        var def = ConfigResources.byPath(path);
        var setup = workflow.requireEditable(setupId, Phase.P04);
        var current = row(def, id);
        if (def.dated() && ((LocalDate) current.get("effective_date")).isBefore(setup.getPlanYearStartDate())) {
            requireInEffectOn(def, current, setup.getPlanYearStartDate());
            end(def, id, setup);
        } else {
            delete(def, id, setup);
        }
    }

    // ---------- change rule internals ----------

    /** Ends a row the day before the new plan year (or deletes it if it starts then) and cascades to its children. */
    private void end(ResourceDef def, Long id, SetupRequest setup) {
        var start = setup.getPlanYearStartDate();
        var current = row(def, id);
        for (var child : def.children()) {
            var childDef = ConfigResources.byTable(child.table()).orElseThrow();
            rows.childIds(child, id, start).forEach(childId -> end(childDef, childId, setup));
        }
        if (!((LocalDate) current.get("effective_date")).isBefore(start)) {
            rows.delete(def, id);
            audit.record(setup.getId(), def.table(), id, AuditAction.DELETE, current, null);
        } else {
            rows.endBefore(def, id, start);
            audit.record(setup.getId(), def.table(), id, AuditAction.UPDATE, current, row(def, id));
        }
    }

    private void delete(ResourceDef def, Long id, SetupRequest setup) {
        var current = row(def, id);
        for (var child : def.children()) {
            var childDef = ConfigResources.byTable(child.table()).orElseThrow();
            for (var childId : rows.childIds(child, id, null)) {
                var childRow = row(childDef, childId);
                if (childDef.dated() && ((LocalDate) childRow.get("effective_date")).isBefore(setup.getPlanYearStartDate())) {
                    throw new ApiException(ErrorCode.INVALID_TRANSITION, "Rows in " + child.table() + " already in effect point to this row");
                }
                delete(childDef, childId, setup);
            }
        }
        try {
            rows.delete(def, id);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "This row is still referenced and cannot be deleted");
        }
        audit.record(setup.getId(), def.table(), id, AuditAction.DELETE, current, null);
    }

    private Map<String, Object> row(ResourceDef def, Long id) {
        return rows.find(def, id).orElseThrow(() -> ApiException.notFound(def.path() + " " + id));
    }

    private static void requireInEffectOn(ResourceDef def, Map<String, Object> row, LocalDate start) {
        if (def.dated() && ((LocalDate) row.get("end_date")).isBefore(start)) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "This row has already ended before the new plan year");
        }
    }

    private static void requireCurrentVersion(Map<String, Object> row, Map<String, Object> body) {
        var expected = body.get("updatedAt");
        var actual = row.get("updated_at");
        if (expected != null && actual != null && !LocalDateTime.parse(expected.toString()).equals(actual)) {
            throw new ApiException(ErrorCode.STALE_UPDATE, "Reload the row and apply your change again");
        }
    }

    // ---------- validation ----------

    private Map<String, Object> values(ResourceDef def, Map<String, Object> body, boolean partial) {
        var values = new LinkedHashMap<String, Object>();
        for (var c : def.columns()) {
            if (!body.containsKey(c.json())) {
                if (!partial && c.required()) throw ApiException.field(c.json(), label(c) + " is required");
                continue;
            }
            var v = coerce(c, body.get(c.json()));
            if (v == null && c.required()) throw ApiException.field(c.json(), label(c) + " is required");
            if (v instanceof String str && c.maxLength() > 0 && str.length() > c.maxLength()) {
                throw ApiException.field(c.json(), label(c) + " must be at most " + c.maxLength() + " characters");
            }
            values.put(c.name(), v);
        }
        return values;
    }

    private void check(ResourceDef def, Map<String, Object> row, Long id, SetupRequest setup) {
        var start = setup.getPlanYearStartDate();
        for (var c : def.columns()) {
            var v = row.get(c.name());
            if (c.ref() == null || v == null) continue;
            var dated = ConfigResources.byTable(c.ref().table()).map(ResourceDef::dated).orElse(false);
            if (!rows.referenceExists(c.ref(), v, dated, start)) {
                throw ApiException.field(c.json(), label(c) + " " + v + (dated ? " is not in effect for the new plan year" : " does not exist"));
            }
        }
        def.validator().validate(row, id, rows.validationContext(setup));
    }

    private static Object coerce(Column c, Object v) {
        if (v == null || (v instanceof String str && str.isBlank() && c.type() != ResourceDef.Type.STRING)) return null;
        try {
            return switch (c.type()) {
                case STRING -> v.toString().trim();
                case LONG -> v instanceof Number n ? n.longValue() : Long.parseLong(v.toString());
                case INT -> v instanceof Number n ? n.intValue() : Integer.parseInt(v.toString());
                case BOOLEAN -> v instanceof Boolean b ? b : Boolean.parseBoolean(v.toString());
                case DATE -> v instanceof LocalDate d ? d : LocalDate.parse(v.toString());
            };
        } catch (RuntimeException e) {
            throw ApiException.field(c.json(), label(c) + " has an invalid value");
        }
    }

    private static String label(Column c) {
        var s = c.name().replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static Map<String, Object> view(ResourceDef def, Map<String, Object> row, LocalDate on) {
        var out = new LinkedHashMap<String, Object>();
        row.forEach((k, v) -> out.put(ResourceDef.camel(k), v));
        if (def.dated()) out.put("continues", ((LocalDate) row.get("effective_date")).isBefore(on));
        return out;
    }
}
