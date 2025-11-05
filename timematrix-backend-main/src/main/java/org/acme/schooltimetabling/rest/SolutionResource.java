package org.acme.schooltimetabling.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.schooltimetabling.dataset.JobStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

@Path("/solution")
public class SolutionResource {

    @Inject
    JobStore jobStore;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response getSolution(@QueryParam("datasetId") String datasetId) {
        if (datasetId == null || datasetId.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Missing datasetId"))
                    .build();
        }
        var jobOpt = jobStore.get(datasetId);
        if (jobOpt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("message", "No job found for datasetId. Call /solve first."))
                    .build();
        }
        String jobId = jobOpt.get();
        try {
            HttpClient client = HttpClient.newHttpClient();
            URI uri = URI.create("http://localhost:8080/timetables/" + jobId);
            HttpRequest req = HttpRequest.newBuilder(uri).GET().build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            return Response.status(res.statusCode())
                    .type(MediaType.APPLICATION_JSON)
                    .entity(res.body())
                    .build();
        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("message", "Failed to fetch solution: " + e.getMessage()))
                    .build();
        }
    }
}