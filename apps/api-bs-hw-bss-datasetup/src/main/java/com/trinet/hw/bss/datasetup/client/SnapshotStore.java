package com.trinet.hw.bss.datasetup.client;

import com.trinet.hw.bss.datasetup.config.SetupProperties;
import com.trinet.hw.bss.datasetup.entity.converter.JsonConverters;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Keeps each BPL payload with its SHA-256 (TDD 13.4). Local directory here; S3 bucket in DCP environments. */
@Component
@RequiredArgsConstructor
public class SnapshotStore {

    public record Snapshot(String location, String sha256) {}

    private final SetupProperties props;
    private final Clock clock;

    public Snapshot store(Long setupRequestId, byte[] payload) {
        var file = Path.of(props.snapshotDir(), "bpl", String.valueOf(setupRequestId), Instant.now(clock).toEpochMilli() + ".json");
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, payload);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Snapshot(file.toAbsolutePath().toString(), sha256(payload));
    }

    public byte[] read(String location) {
        try {
            return Files.readAllBytes(Path.of(location));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public BplPayload payload(String location) {
        return JsonConverters.read(new String(read(location), StandardCharsets.UTF_8), BplPayload.class);
    }

    public static String sha256(byte[] payload) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
