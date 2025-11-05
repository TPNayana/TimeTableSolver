package org.acme.schooltimetabling.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.acme.schooltimetabling.dataset.DatasetStore;

import java.util.ArrayList;
import java.util.List;

@Path("/datasets")
public class DatasetsResource {

    @Inject
    DatasetStore datasetStore;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<String> list() {
        return new ArrayList<>(datasetStore.ids());
    }
}