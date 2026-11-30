package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.RuleDao;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.repository.RuleRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RuleDaoImpl implements RuleDao {

    private final RuleRepository rules;

    @Override
    public List<Rule> live() {
        return rules.live();
    }

    @Override
    public List<Rule> latest() {
        return rules.latest();
    }

    @Override
    public List<Rule> versions(String ruleId) {
        return rules.versions(ruleId);
    }

    @Override
    public Optional<Rule> newest(String ruleId) {
        return rules.versions(ruleId).stream().findFirst();
    }

    @Override
    public boolean exists(String ruleId) {
        return rules.exists(ruleId);
    }

    @Override
    public void insert(Rule rule) {
        rules.insert(rule);
    }

    @Override
    public void approve(Long pk, String by, LocalDateTime at) {
        rules.approve(pk, by, at);
    }

    @Override
    public void retire(String ruleId) {
        rules.retire(ruleId);
    }
}
