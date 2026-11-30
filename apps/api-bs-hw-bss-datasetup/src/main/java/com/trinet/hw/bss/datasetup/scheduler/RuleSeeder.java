package com.trinet.hw.bss.datasetup.scheduler;

import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.service.RuleService;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

/**
 * Loads validation/rules.yml into the library on start-up: every rule not yet in the library becomes version 1,
 * approved by SYSTEM. Rules already in the library are left alone; they change only through the rule library.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RuleSeeder implements ApplicationRunner {

    public static final String FILE = "validation/rules.yml";

    private final RuleService rules;
    private final Clock clock;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        var added = rules.seedMissing(definitions());
        if (added > 0) log.info("Validation rule library: {} rule(s) added from {}", added, FILE);
    }

    @SuppressWarnings("unchecked")
    List<Rule> definitions() throws IOException {
        try (InputStream in = new ClassPathResource(FILE).getInputStream()) {
            List<Map<String, Object>> list = new Yaml().load(in);
            var now = LocalDateTime.now(clock);
            return list.stream().map(m -> {
                var stages = EnumSet.noneOf(Stage.class);
                ((List<String>) m.get("stages")).forEach(s -> stages.add(Stage.valueOf(s)));
                var sql = (String) m.get("sql");
                return new Rule(null, (String) m.get("id"), 1, (String) m.get("area"), (String) m.get("title"), (String) m.get("fix"),
                        Severity.valueOf((String) m.get("severity")), stages, Rule.Kind.valueOf((String) m.get("kind")),
                        sql == null ? null : sql.strip(), "BSS Data Setup", Rule.Status.APPROVED, "SYSTEM", now, "SYSTEM", now);
            }).toList();
        }
    }
}
