package org.acme.schooltimetabling.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.schooltimetabling.dataset.JobStore;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Build a timetable from datasetId and submit it to the solver.
 * Also stores datasetId -> jobId mapping for later retrieval.
 */
@Path("/solve")
public class SolveDatasetResource {

    @Inject
    JobStore jobStore;

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    public Response solve(@QueryParam("datasetId") String datasetId) {
        if (datasetId == null || datasetId.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Missing datasetId"))
                    .build();
        }
        try {
            HttpClient client = HttpClient.newHttpClient();

            // 1) Build timetable JSON from stored dataset
            String encoded = URLEncoder.encode(datasetId, StandardCharsets.UTF_8);
            URI buildUri = URI.create("http://localhost:8080/datasets/" + encoded + "/timetable");
            HttpRequest buildReq = HttpRequest.newBuilder(buildUri).GET().build();
            HttpResponse<String> buildRes = client.send(buildReq, HttpResponse.BodyHandlers.ofString());
            if (buildRes.statusCode() != 200) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("message", "Failed to build timetable: HTTP " + buildRes.statusCode(), "body", buildRes.body()))
                        .build();
            }

            // 2) Submit to solver
            URI solveUri = URI.create("http://localhost:8080/timetables");
            HttpRequest solveReq = HttpRequest.newBuilder(solveUri)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(buildRes.body()))
                    .build();
            HttpResponse<String> solveRes = client.send(solveReq, HttpResponse.BodyHandlers.ofString());
            if (solveRes.statusCode() != 200 && solveRes.statusCode() != 202) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("message", "Solver rejected the request: HTTP " + solveRes.statusCode(), "body", solveRes.body()))
                        .build();
            }

            // /timetables returns plain text jobId
            String jobId = solveRes.body().trim();

            // 3) Remember mapping for this dataset
            jobStore.put(datasetId, jobId);

            return Response.ok(Map.of("jobId", jobId)).build();

        } catch (Exception e) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("message", "Solve failed: " + e.getMessage()))
                    .build();
        }
    }
}