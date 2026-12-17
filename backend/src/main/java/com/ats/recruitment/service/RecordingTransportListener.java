package com.ats.recruitment.service;

import jakarta.mail.event.TransportEvent;
import jakarta.mail.event.TransportListener;

import java.util.concurrent.atomic.AtomicBoolean;

final class RecordingTransportListener implements TransportListener {

    private final AtomicBoolean accepted = new AtomicBoolean(false);
    private final AtomicBoolean rejected = new AtomicBoolean(false);

    @Override
    public void messageDelivered(TransportEvent e) {
        accepted.set(true);
    }

    @Override
    public void messageNotDelivered(TransportEvent e) {
        rejected.set(true);
    }

    @Override
    public void messagePartiallyDelivered(TransportEvent e) {
        rejected.set(true);
    }

    boolean isAccepted() {
        return accepted.get();
    }

    boolean isRejected() {
        return rejected.get();
    }
}
