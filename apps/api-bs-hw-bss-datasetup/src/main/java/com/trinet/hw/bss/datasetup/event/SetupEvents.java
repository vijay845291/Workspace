package com.trinet.hw.bss.datasetup.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.config.SetupProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Writes the setup log records hw-bss-setup-{activated|completed|failed} with the TDD 8.3 envelope, one JSON line each.
 * There is no event bus (D-38): consumers read the active-plan view through the API, and monitoring alerts on failed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SetupEvents {

    public enum Verb { Activated, Completed, Failed }

    private final ObjectMapper mapper;
    private final SetupProperties props;
    private final Clock clock;

    public Map<String, Object> publish(Verb verb, Map<String, Object> payload) {
        var envelope = new LinkedHashMap<String, Object>();
        envelope.put("requestIdentifier", UUID.randomUUID().toString());
        envelope.put("producer", "HW");
        envelope.put("owner", "BSS Data Setup");
        envelope.put("timeStamp", Instant.now(clock).toString());
        envelope.put("contentType", "application/json");
        envelope.put("contentVersion", "v1");
        envelope.put("subject", "setup");
        envelope.put("verb", verb.name());
        envelope.put("payload", payload);
        var topic = props.eventTopicPrefix() + "-" + verb.name().toLowerCase();
        try {
            log.info("event {} {}", topic, mapper.writeValueAsString(envelope));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        return envelope;
    }
}
