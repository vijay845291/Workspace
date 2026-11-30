package com.trinet.hw.bss.datasetup.client;

/** Read-only access to BPL (BR-11). The REST client for api-bs-hw-benplanlib-plan replaces the mock. */
public interface BplClient {

    /** Raw payload (kept as the snapshot) and its parsed form. */
    record Response(byte[] raw, BplPayload payload) {}

    /** @throws BplException when BPL is unreachable, errors or times out (E1). */
    Response fetch(String exchange, String quarter);

    class BplException extends RuntimeException {
        public BplException(String message) {
            super(message);
        }
    }
}
