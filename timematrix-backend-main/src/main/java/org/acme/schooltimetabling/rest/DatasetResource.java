package org.acme.schooltimetabling.rest;

import io.smallrye.common.annotation.Blocking;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path; // annotation
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.schooltimetabling.dataset.DatasetRecord;
import org.acme.schooltimetabling.dataset.DatasetStore;
import org.acme.schooltimetabling.rest.dto.DatasetImportResponse;
import org.acme.schooltimetabling.rest.dto.DatasetSummary;
import org.jboss.resteasy.reactive.MultipartForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files; // do NOT import java.nio.file.Path; use FQN where needed
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Path("/import/dataset")
public class DatasetResource {

    @Inject
    DatasetStore datasetStore;

    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    @Blocking
    public Response importDataset(@MultipartForm DatasetImportForm form) {
        if (form == null || form.file == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(new ErrorMessage("Missing 'file' part in multipart form."))
                    .build();
        }
        FileUpload upload = form.file;
        String datasetId = java.util.UUID.randomUUID().toString();
        String fileName = upload.fileName();
        String inferred = inferFormat(fileName);
        String format = (form.format != null && !form.format.isBlank()) ? form.format : inferred;

        try {
            if (!"ZIP".equalsIgnoreCase(format)) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(new ErrorMessage("Unsupported format: " + format + ". Please upload a ZIP containing CSVs."))
                        .build();
            }

            // 1) Extract CSV strings from the ZIP
            DatasetRecord record = extractZip(upload.uploadedFile());

            // 2) Compute summary
            DatasetSummary summary = summarize(record);

            // 3) Store in memory
            datasetStore.put(datasetId, record);

            DatasetImportResponse resp = new DatasetImportResponse(
                    datasetId, fileName, format, "Parsed OK", summary
            );
            return Response.ok(resp).build();

        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(new ErrorMessage("Failed to parse dataset: " + e.getMessage()))
                    .build();
        }
    }

    private String inferFormat(String fileName) {
        if (fileName == null) return "UNKNOWN";
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".zip")) return "ZIP";
        if (lower.endsWith(".xlsx")) return "XLSX";
        if (lower.endsWith(".csv")) return "CSV";
        return "UNKNOWN";
    }

    // Extract all required CSVs out of the ZIP into a DatasetRecord
    private DatasetRecord extractZip(java.nio.file.Path zipPath) throws IOException {
        String subjectsCsv = null;
        String teachersCsv = null;
        String groupsCsv = null;
        String roomsCsv = null;
        String timeslotsCsv = null;

        try (InputStream fis = Files.newInputStream(zipPath);
             ZipInputStream zis = new ZipInputStream(fis)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName().toLowerCase(Locale.ROOT);
                String content = readAll(zis); // do not close zis here
                if (name.endsWith("subjects.csv")) subjectsCsv = content;
                else if (name.endsWith("teachers.csv")) teachersCsv = content;
                else if (name.endsWith("groups.csv")) groupsCsv = content;
                else if (name.endsWith("rooms.csv")) roomsCsv = content;
                else if (name.endsWith("timeslots.csv")) timeslotsCsv = content;
            }
        }

        if (subjectsCsv == null || teachersCsv == null || groupsCsv == null || roomsCsv == null || timeslotsCsv == null) {
            throw new IllegalArgumentException("ZIP must contain subjects.csv, teachers.csv, groups.csv, rooms.csv, timeslots.csv");
        }
        return new DatasetRecord(subjectsCsv, teachersCsv, groupsCsv, roomsCsv, timeslotsCsv);
    }

    // Build a summary (counts + warnings) from CSV strings
    private DatasetSummary summarize(DatasetRecord rec) throws IOException {
        int subjects = countRows(rec.subjectsCsv) - 1;
        int teachers = countRows(rec.teachersCsv) - 1;
        int groups = countRows(rec.groupsCsv) - 1;
        int rooms = countRows(rec.roomsCsv) - 1;
        int timeslots = countRows(rec.timeslotsCsv) - 1;

        Set<String> subjectSet = readSubjectNames(rec.subjectsCsv);
        LessonCountResult lcr = computeLessonCountFromGroups(rec.groupsCsv, subjectSet);

        DatasetSummary summary = new DatasetSummary(subjects, teachers, groups, rooms, timeslots, lcr.totalLessons);
        if (!lcr.warnings.isEmpty()) {
            summary.warnings = lcr.warnings.toArray(new String[0]);
        }
        return summary;
    }

    // Read current ZIP entry fully without closing ZipInputStream
    private static String readAll(ZipInputStream zis) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int len;
        while ((len = zis.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        String s = baos.toString(StandardCharsets.UTF_8);
        if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
            s = s.substring(1);
        }
        return s;
    }

    private static int countRows(String csv) throws IOException {
        int count = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new java.io.ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                count++;
            }
        }
        return count;
    }

    private static Set<String> readSubjectNames(String subjectsCsv) throws IOException {
        Set<String> set = new HashSet<>();
        List<String[]> rows = readCsv(subjectsCsv);
        boolean headerSkipped = false;
        for (String[] row : rows) {
            if (!headerSkipped) { headerSkipped = true; continue; }
            if (row.length == 0) continue;
            String name = unquote(row[0]).trim();
            if (!name.isEmpty()) set.add(name);
        }
        return set;
    }

    private static class LessonCountResult {
        int totalLessons;
        List<String> warnings = new ArrayList<>();
    }

    private static LessonCountResult computeLessonCountFromGroups(String groupsCsv, Set<String> subjectSet) throws IOException {
        LessonCountResult result = new LessonCountResult();
        List<String[]> rows = readCsv(groupsCsv);
        boolean headerSkipped = false;
        for (String[] row : rows) {
            if (!headerSkipped) { headerSkipped = true; continue; }
            if (row.length < 3) continue;
            String required = unquote(row[2]).trim();
            if (required.isEmpty()) continue;
            String[] pairs = required.split(";");
            for (String p : pairs) {
                String trimmed = p.trim();
                if (trimmed.isEmpty()) continue;
                String[] parts = trimmed.split(":");
                if (parts.length != 2) continue;
                String subject = parts[0].trim();
                String hoursStr = parts[1].trim();
                if (!subjectSet.contains(subject)) {
                    result.warnings.add("Unknown subject in groups.requiredSubjects: " + subject);
                }
                try {
                    int hours = Integer.parseInt(hoursStr);
                    result.totalLessons += Math.max(0, hours);
                } catch (NumberFormatException e) {
                    result.warnings.add("Invalid hours for subject '" + subject + "': " + hoursStr);
                }
            }
        }
        return result;
    }

    private static List<String[]> readCsv(String csv) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new java.io.ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                if (first) { line = stripBom(line); first = false; }
                if (line.trim().isEmpty()) continue;
                rows.add(parseCsvLine(line));
            }
        }
        return rows;
    }

    private static String stripBom(String s) {
        if (s != null && !s.isEmpty() && s.charAt(0) == '\uFEFF') {
            return s.substring(1);
        }
        return s;
    }

    private static String[] parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                out.add(unquote(cur.toString()));
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(unquote(cur.toString()));
        return out.toArray(new String[0]);
    }

    private static String unquote(String s) {
        if (s == null) return "";
        s = s.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1);
        }
        return s.trim();
    }

    public static final class ErrorMessage {
        public String message;
        public ErrorMessage() {}
        public ErrorMessage(String message) { this.message = message; }
    }
}