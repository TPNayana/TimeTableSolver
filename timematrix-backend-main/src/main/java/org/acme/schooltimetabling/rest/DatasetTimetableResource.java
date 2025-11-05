package org.acme.schooltimetabling.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.schooltimetabling.dataset.DatasetRecord;
import org.acme.schooltimetabling.dataset.DatasetStore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Builds a timetable JSON from a stored datasetId (CSV ZIP already imported).
 * Returns the exact shape that /timetables accepts: { name, timeslots, rooms, lessons, score, solverStatus }.
 */
@Path("/datasets/{datasetId}/timetable")
public class DatasetTimetableResource {

    @Inject
    DatasetStore datasetStore;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response build(@PathParam("datasetId") String datasetId) {
        DatasetRecord rec = datasetStore.get(datasetId).orElse(null);
        if (rec == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("message", "Unknown datasetId: " + datasetId))
                    .build();
        }
        try {
            Map<String, Object> json = buildTimetableJson(rec, "Dataset-" + datasetId);
            return Response.ok(json).build();
        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Failed to build timetable: " + e.getMessage()))
                    .build();
        }
    }

    private Map<String, Object> buildTimetableJson(DatasetRecord rec, String name) throws IOException {
        // Timeslots
        List<String[]> tsRows = readCsv(rec.timeslotsCsv);
        List<Map<String, Object>> timeslots = new ArrayList<>();
        int tsId = 0;
        boolean header = true;
        for (String[] row : tsRows) {
            if (header) { header = false; continue; }
            if (row.length < 3) continue;
            String day = normalizeDay(row[0]);
            String start = toHms(row[1]);
            String end = toHms(row[2]);
            Map<String, Object> t = new LinkedHashMap<>();
            t.put("id", String.valueOf(tsId++));
            t.put("dayOfWeek", day);
            t.put("startTime", start);
            t.put("endTime", end);
            timeslots.add(t);
        }

        // Rooms
        List<String[]> roomRows = readCsv(rec.roomsCsv);
        List<Map<String, Object>> rooms = new ArrayList<>();
        int roomId = 0;
        header = true;
        for (String[] row : roomRows) {
            if (header) { header = false; continue; }
            if (row.length < 1) continue;
            String nameCol = row[0].trim();
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", String.valueOf(roomId++));
            r.put("name", nameCol);
            rooms.add(r);
        }

        // Teacher qualifications: subject -> list of teachers
        Map<String, List<String>> subjectToTeachers = new HashMap<>();
        List<String[]> teacherRows = readCsv(rec.teachersCsv);
        header = true;
        for (String[] row : teacherRows) {
            if (header) { header = false; continue; }
            if (row.length < 2) continue;
            String teacherName = row[0].trim();
            String qualified = row[1] == null ? "" : row[1].trim();
            if (!qualified.isEmpty()) {
                String[] subs = qualified.split("[;,|]");
                for (String s : subs) {
                    String sub = s.trim();
                    if (sub.isEmpty()) continue;
                    subjectToTeachers.computeIfAbsent(sub, k -> new ArrayList<>()).add(teacherName);
                }
            }
        }

        // Lessons from groups.requiredSubjects
        List<Map<String, Object>> lessons = new ArrayList<>();
        List<String[]> groupRows = readCsv(rec.groupsCsv);
        header = true;
        int lessonId = 0;
        Map<String, Integer> rrIndex = new HashMap<>(); // round-robin index per subject
        for (String[] row : groupRows) {
            if (header) { header = false; continue; }
            if (row.length < 3) continue;
            String groupName = row[0].trim();
            String required = row[2] == null ? "" : row[2].trim();
            if (required.isEmpty()) continue;
            String[] pairs = required.split(";");
            for (String p : pairs) {
                String trimmed = p.trim();
                if (trimmed.isEmpty()) continue;
                String[] parts = trimmed.split(":");
                if (parts.length != 2) continue;
                String subject = parts[0].trim();
                int hours;
                try {
                    hours = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                List<String> teachers = subjectToTeachers.getOrDefault(subject, List.of());
                if (teachers.isEmpty()) {
                    // If no teacher qualified, still create lessons with teacher left blank (UI will show Unassigned)
                    for (int i = 0; i < hours; i++) {
                        lessons.add(lessonJson(lessonId++, subject, "", groupName));
                    }
                } else {
                    if (!rrIndex.containsKey(subject)) rrIndex.put(subject, 0);
                    for (int i = 0; i < hours; i++) {
                        int idx = rrIndex.get(subject) % teachers.size();
                        rrIndex.put(subject, rrIndex.get(subject) + 1);
                        String teacher = teachers.get(idx);
                        lessons.add(lessonJson(lessonId++, subject, teacher, groupName));
                    }
                }
            }
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", name);
        root.put("timeslots", timeslots);
        root.put("rooms", rooms);
        root.put("lessons", lessons);
        root.put("score", null);
        root.put("solverStatus", null);
        return root;
    }

    private Map<String, Object> lessonJson(int id, String subject, String teacher, String group) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("subject", subject);
        m.put("teacher", teacher);
        m.put("studentGroup", group);
        m.put("timeslot", null);
        m.put("room", null);
        return m;
    }

    private static String normalizeDay(String d) {
        String u = (d == null ? "" : d.trim().toUpperCase(Locale.ROOT));
        if (u.startsWith("MON")) return "MONDAY";
        if (u.startsWith("TUE")) return "TUESDAY";
        if (u.startsWith("WED")) return "WEDNESDAY";
        if (u.startsWith("THU")) return "THURSDAY";
        if (u.startsWith("FRI")) return "FRIDAY";
        if (u.startsWith("SAT")) return "SATURDAY";
        if (u.startsWith("SUN")) return "SUNDAY";
        return u;
    }

    private static String toHms(String hhmm) {
        String s = (hhmm == null ? "" : hhmm.trim());
        if (s.length() == 5 && s.charAt(2) == ':') {
            return s + ":00";
        }
        return s; // assume already HH:mm:ss
    }

    // Minimal CSV reader (comma-delimited, supports quoted fields)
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
        if (s != null && !s.isEmpty() && s.charAt(0) == '\uFEFF') return s.substring(1);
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
}