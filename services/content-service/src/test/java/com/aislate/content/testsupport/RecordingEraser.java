package com.aislate.content.testsupport;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.aislate.content.shared.messaging.UserContentEraser;

/** Fake slice eraser that records every erasure request it receives. */
public class RecordingEraser implements UserContentEraser {

    private final List<UUID> erasedUsers = new ArrayList<>();
    private final long rowsPerErasure;

    public RecordingEraser(long rowsPerErasure) {
        this.rowsPerErasure = rowsPerErasure;
    }

    @Override
    public long eraseFor(UUID userId) {
        erasedUsers.add(userId);
        return rowsPerErasure;
    }

    public List<UUID> erasedUsers() {
        return erasedUsers;
    }
}
