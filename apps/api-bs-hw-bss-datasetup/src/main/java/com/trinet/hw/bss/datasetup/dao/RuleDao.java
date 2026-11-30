package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.model.Rule;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** The validation rule library: every version of every rule. */
public interface RuleDao {

    /** The live rules: the highest APPROVED version of every rule that is not retired. */
    List<Rule> live();

    /** The newest version of every rule (draft, approved or retired). */
    List<Rule> latest();

    /** Every version of a rule, newest first. */
    List<Rule> versions(String ruleId);

    Optional<Rule> newest(String ruleId);

    boolean exists(String ruleId);

    void insert(Rule rule);

    void approve(Long pk, String by, LocalDateTime at);

    /** Takes every version of the rule out of use. */
    void retire(String ruleId);
}
