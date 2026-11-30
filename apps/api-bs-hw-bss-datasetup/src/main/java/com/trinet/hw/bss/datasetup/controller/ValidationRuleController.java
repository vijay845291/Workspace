package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.ValidationRules;
import com.trinet.hw.bss.datasetup.dto.RuleChange;
import com.trinet.hw.bss.datasetup.dto.RuleInput;
import com.trinet.hw.bss.datasetup.dto.RuleTestRun;
import com.trinet.hw.bss.datasetup.dto.RuleView;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.service.RuleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-42: the validation rule library. Every change is a new DRAFT version; a second Admin approves it before it runs. */
@RestController
@RequestMapping(ValidationRules.ROOT)
@RequiredArgsConstructor
public class ValidationRuleController {

    private static final String RULE_ID = "[A-Z]{3}-\\d{2}";

    private final RuleService rules;

    /** The newest version of each rule with the version live today. */
    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<RuleView> list() {
        return rules.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:rule:write')")
    public Rule create(@Valid @RequestBody RuleInput in) {
        return rules.create(in);
    }

    /** With every version, newest first. */
    @GetMapping(ValidationRules.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public RuleView get(@PathVariable @Pattern(regexp = RULE_ID) String ruleId) {
        return rules.get(ruleId);
    }

    /** Definition fields make a new DRAFT; status APPROVED (rule:approve, not the author) or RETIRED goes on its own. */
    @PatchMapping(ValidationRules.BY_ID)
    @PreAuthorize("hasAnyAuthority('bss-setup:rule:write', 'bss-setup:rule:approve')")
    public Rule change(@PathVariable @Pattern(regexp = RULE_ID) String ruleId, @Valid @RequestBody RuleChange change) {
        return rules.change(ruleId, change);
    }

    /** Runs a saved rule or an unsaved draft against a setup; nothing is stored. */
    @PostMapping(ValidationRules.TEST_RUNS)
    @PreAuthorize("hasAuthority('bss-setup:rule:write')")
    public CheckResult test(@Valid @RequestBody RuleTestRun run) {
        return rules.test(run);
    }
}
