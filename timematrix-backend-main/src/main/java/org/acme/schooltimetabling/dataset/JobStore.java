package org.acme.schooltimetabling.dataset;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class JobStore {
    private final Map<String, String> datasetToJob = new ConcurrentHashMap<>();

    public void put(String datasetId, String jobId) {
        datasetToJob.put(datasetId, jobId);
    }

    public Optional<String> get(String datasetId) {
        return Optional.ofNullable(datasetToJob.get(datasetId));
    }

    public void remove(String datasetId) {
        datasetToJob.remove(datasetId);
    }

    public Map<String, String> all() {
        return Map.copyOf(datasetToJob);
    }
}