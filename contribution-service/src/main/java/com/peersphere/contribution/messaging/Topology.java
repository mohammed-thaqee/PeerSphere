package com.peersphere.contribution.messaging;

/**
 * Names shared by every service that publishes events. The Learning and Community services declare
 * the same queue, so events published before this service first starts are kept, not lost.
 */
public final class Topology {

    public static final String EXCHANGE = "peersphere.events";
    public static final String QUEUE = "contribution.events";
    public static final String DEAD_LETTER_EXCHANGE = "peersphere.events.dlx";
    public static final String DEAD_LETTER_QUEUE = "contribution.events.dlq";

    private Topology() {
    }
}
