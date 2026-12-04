package com.insurance.agent.service;

import com.insurance.agent.model.ToolAuditEntry;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class ToolAuditService {

    private final List<ToolAuditEntry> entries = new CopyOnWriteArrayList<>();

    public void record(String toolType, String toolName, String arguments, String outcome, long durationMs) {
        entries.add(new ToolAuditEntry(
                Instant.now(),
                toolType,
                toolName,
                arguments,
                outcome,
                durationMs
        ));
    }

    public List<ToolAuditEntry> getAllEntries() {
        return List.copyOf(entries);
    }
}
