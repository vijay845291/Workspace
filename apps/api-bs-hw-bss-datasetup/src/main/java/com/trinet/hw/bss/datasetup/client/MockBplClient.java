package com.trinet.hw.bss.datasetup.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.config.SetupProperties;
import com.trinet.hw.bss.datasetup.config.SetupProperties.MockBehaviour;
import java.io.IOException;
import java.util.ArrayList;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Serves BPL responses from JSON fixtures ({exchange}_{quarter}.json).
 * Behaviour can be switched to INVALID (duplicate plan ID) or UNAVAILABLE (HTTP 503) to exercise E1.
 */
@Slf4j
@Component
public class MockBplClient implements BplClient {

    private final ResourceLoader resources;
    private final ObjectMapper mapper;
    private final String location;
    @Getter @Setter
    private volatile MockBehaviour behaviour;

    public MockBplClient(ResourceLoader resources, ObjectMapper mapper, SetupProperties props) {
        this.resources = resources;
        this.mapper = mapper;
        this.location = props.bpl().mockFixtureLocation();
        this.behaviour = props.bpl().mockBehaviour();
    }

    @Override
    public Response fetch(String exchange, String quarter) {
        if (behaviour == MockBehaviour.UNAVAILABLE) {
            throw new BplException("BPL unavailable: HTTP 503 from api-bs-hw-benplanlib-plan");
        }
        var resource = resources.getResource(location + exchange + "_" + quarter + ".json");
        if (!resource.exists()) {
            throw new BplException("BPL has no plans for " + exchange + " " + quarter);
        }
        try {
            var raw = resource.getContentAsByteArray();
            var payload = mapper.readValue(raw, BplPayload.class);
            if (behaviour == MockBehaviour.INVALID) {
                var plans = new ArrayList<>(payload.plans());
                plans.add(plans.get(0));
                payload = new BplPayload(payload.exchange(), payload.quarter(), payload.benefitTypes(), payload.carriers(), plans);
                raw = mapper.writeValueAsBytes(payload);
            }
            log.info("Mock BPL served {} plans for {} {} ({})", payload.plans().size(), exchange, quarter, behaviour);
            return new Response(raw, payload);
        } catch (IOException e) {
            throw new BplException("BPL response could not be read: " + e.getMessage());
        }
    }
}
