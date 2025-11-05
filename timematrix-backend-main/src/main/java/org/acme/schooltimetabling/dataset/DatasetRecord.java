package org.acme.schooltimetabling.dataset;

public class DatasetRecord {
    public final String subjectsCsv;
    public final String teachersCsv;
    public final String groupsCsv;
    public final String roomsCsv;
    public final String timeslotsCsv;

    public DatasetRecord(String subjectsCsv, String teachersCsv, String groupsCsv,
                         String roomsCsv, String timeslotsCsv) {
        this.subjectsCsv = subjectsCsv;
        this.teachersCsv = teachersCsv;
        this.groupsCsv = groupsCsv;
        this.roomsCsv = roomsCsv;
        this.timeslotsCsv = timeslotsCsv;
    }
}