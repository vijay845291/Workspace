package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.model.Stage;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** Either definition fields (a new DRAFT version with those fields changed) or {@code status} (APPROVED or RETIRED), not both. */
public record RuleChange(@Pattern(regexp = "(?s).*\\S.*", message = "Area must not be blank") String area,
                         @Pattern(regexp = "(?s).*\\S.*", message = "Title must not be blank") String title,
                         String fix,
                         Severity severity,
                         @Size(min = 1, message = "Choose at least one stage") Set<Stage> stages,
                         String sql,
                         String owner,
                         Rule.Status status) {

    public boolean changesDefinition() {
        return Stream.of(area, title, fix, severity, stages, sql, owner).anyMatch(Objects::nonNull);
    }
}
