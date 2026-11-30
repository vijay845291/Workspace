package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.RuleDao;
import com.trinet.hw.bss.datasetup.dto.RuleChange;
import com.trinet.hw.bss.datasetup.dto.RuleInput;
import com.trinet.hw.bss.datasetup.dto.RuleTestRun;
import com.trinet.hw.bss.datasetup.dto.RuleView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.RuleService;
import com.trinet.hw.bss.datasetup.service.SetupRequestService;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.service.support.SqlGuard;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RuleServiceImpl implements RuleService {

    private static final String RULE_WRITE = "bss-setup:rule:write";
    private static final String RULE_APPROVE = "bss-setup:rule:approve";

    private final RuleDao rules;
    private final ValidationService validation;
    private final SqlGuard guard;
    private final SetupRequestService setups;
    private final AuditService audit;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<RuleView> list() {
        var live = liveVersions();
        return rules.latest().stream().map(r -> new RuleView(r, live.get(r.ruleId()), null)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RuleView get(String ruleId) {
        var versions = rules.versions(ruleId);
        if (versions.isEmpty()) throw ApiException.notFound("Rule " + ruleId);
        return new RuleView(versions.get(0), liveVersions().get(ruleId), versions);
    }

    private Map<String, Integer> liveVersions() {
        return rules.live().stream().collect(Collectors.toMap(Rule::ruleId, Rule::version));
    }

    @Override
    @Transactional
    public Rule create(RuleInput in) {
        if (rules.exists(in.ruleId())) throw new ApiException(ErrorCode.DUPLICATE, "Rule " + in.ruleId() + " already exists; change it instead");
        guard.check(in.sql());
        var rule = draft(in, 1, Rule.Kind.SQL, in.sql());
        rules.insert(rule);
        audit.record(null, "validation_rule", in.ruleId() + "@1", AuditAction.CREATE, null, rule);
        return rules.newest(in.ruleId()).orElseThrow();
    }

    /** The permission depends on the body (approve or not), so it is checked here rather than on the endpoint. */
    @Override
    @Transactional
    public Rule change(String ruleId, RuleChange c) {
        if (c.status() != null && c.changesDefinition()) {
            throw ApiException.field("status", "Send either definition fields or status, not both");
        }
        if (c.status() == null && !c.changesDefinition()) throw ApiException.field("status", "Send definition fields or a status");
        if (c.status() == Rule.Status.APPROVED) {
            Actor.requirePermission(RULE_APPROVE);
            return approve(ruleId);
        }
        Actor.requirePermission(RULE_WRITE);
        if (c.status() == Rule.Status.RETIRED) return retire(ruleId);
        if (c.status() == Rule.Status.DRAFT) throw ApiException.field("status", "Status is APPROVED or RETIRED; a definition change makes the draft");
        return newVersion(ruleId, c);
    }

    /** A changed rule becomes a new DRAFT version; built-in rules keep their code, only their text, severity and stages change. */
    private Rule newVersion(String ruleId, RuleChange c) {
        var current = newest(ruleId);
        if (current.status() == Rule.Status.DRAFT) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "Version " + current.version() + " is still a draft; approve it first");
        }
        var sql = current.kind() == Rule.Kind.SQL ? Objects.requireNonNullElse(c.sql(), current.sql()) : null;
        if (current.kind() == Rule.Kind.SQL) guard.check(sql);
        var in = new RuleInput(ruleId, Objects.requireNonNullElse(c.area(), current.area()), Objects.requireNonNullElse(c.title(), current.title()),
                c.fix() != null ? c.fix() : current.fix(), Objects.requireNonNullElse(c.severity(), current.severity()),
                Objects.requireNonNullElse(c.stages(), current.stages()), sql, c.owner() != null ? c.owner() : current.owner());
        var rule = draft(in, current.version() + 1, current.kind(), sql);
        rules.insert(rule);
        audit.record(null, "validation_rule", ruleId + "@" + rule.version(), AuditAction.UPDATE, current, rule);
        return rules.newest(ruleId).orElseThrow();
    }

    /** The newest DRAFT goes live; the approver must not be its author. */
    private Rule approve(String ruleId) {
        var draft = newest(ruleId);
        if (draft.status() != Rule.Status.DRAFT) throw new ApiException(ErrorCode.INVALID_TRANSITION, "No draft version to approve");
        var actor = Actor.current().id();
        if (actor.equalsIgnoreCase(draft.createdBy())) {
            throw new ApiException(ErrorCode.APPROVER_IS_CREATOR, "Version " + draft.version() + " was written by " + draft.createdBy()
                    + "; another Admin must approve it");
        }
        rules.approve(draft.pk(), actor, LocalDateTime.now(clock));
        audit.record(null, "validation_rule", ruleId + "@" + draft.version(), AuditAction.STATUS, Map.of("status", "DRAFT"), Map.of("status", "APPROVED"));
        return rules.newest(ruleId).orElseThrow();
    }

    private Rule retire(String ruleId) {
        var current = newest(ruleId);
        rules.retire(ruleId);
        audit.record(null, "validation_rule", ruleId, AuditAction.STATUS, Map.of("status", current.status()), Map.of("status", "RETIRED"));
        return rules.newest(ruleId).orElseThrow();
    }

    @Override
    @Transactional
    public int seedMissing(List<Rule> definitions) {
        int added = 0;
        for (var r : definitions) {
            if (rules.exists(r.ruleId())) continue;
            if (r.kind() == Rule.Kind.SQL) guard.check(r.sql());
            rules.insert(r);
            added++;
        }
        return added;
    }

    @Override
    public CheckResult test(RuleTestRun run) {
        if ((run.ruleId() == null) == (run.draft() == null)) throw ApiException.field("ruleId", "Send exactly one of ruleId and draft");
        var setup = setups.require(run.setupId());
        if (run.ruleId() != null) return validation.test(newest(run.ruleId()), setup);
        guard.check(run.draft().sql());
        return validation.test(draft(run.draft(), 0, Rule.Kind.SQL, run.draft().sql()), setup);
    }

    private Rule newest(String ruleId) {
        return rules.newest(ruleId).orElseThrow(() -> ApiException.notFound("Rule " + ruleId));
    }

    private Rule draft(RuleInput in, int version, Rule.Kind kind, String sql) {
        return new Rule(null, in.ruleId(), version, in.area().trim().toUpperCase(), in.title().trim(), blankToNull(in.fix()), in.severity(),
                EnumSet.copyOf(in.stages()), kind, sql == null ? null : sql.strip(), blankToNull(in.owner()), Rule.Status.DRAFT,
                Actor.current().id(), LocalDateTime.now(clock), null, null);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
