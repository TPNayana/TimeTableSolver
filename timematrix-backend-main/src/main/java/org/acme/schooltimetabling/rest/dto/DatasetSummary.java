package org.acme.schooltimetabling.rest.dto;

public class DatasetSummary {
    public int subjects;
    public int teachers;
    public int groups;
    public int rooms;
    public int timeslots;
    public int lessons;

    // Optional warnings or notes from validation
    public String[] warnings;

    public DatasetSummary() {}

    public DatasetSummary(int subjects, int teachers, int groups, int rooms, int timeslots, int lessons) {
        this.subjects = subjects;
        this.teachers = teachers;
        this.groups = groups;
        this.rooms = rooms;
        this.timeslots = timeslots;
        this.lessons = lessons;
    }
}