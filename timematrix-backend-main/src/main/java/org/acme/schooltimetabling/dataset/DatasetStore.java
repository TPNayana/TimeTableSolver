package org.acme.schooltimetabling.dataset;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class DatasetStore {
    private final Map<String, DatasetRecord> store = new ConcurrentHashMap<>();

    public void put(String datasetId, DatasetRecord record) {
        store.put(datasetId, record);
    }

    public Optional<DatasetRecord> get(String datasetId) {
        return Optional.ofNullable(store.get(datasetId));
    }

    public boolean contains(String datasetId) {
        return store.containsKey(datasetId);
    }

    public Set<String> ids() {
        return store.keySet();
    }

    public void remove(String datasetId) {
        store.remove(datasetId);
    }
}