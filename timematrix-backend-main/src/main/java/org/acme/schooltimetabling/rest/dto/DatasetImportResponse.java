package org.acme.schooltimetabling.rest.dto;

public class DatasetImportResponse {
    public String datasetId;
    public String fileName;
    public String format;
    public String message;
    public DatasetSummary summary; // Optional summary filled after parsing

    public DatasetImportResponse() {}

    public DatasetImportResponse(String datasetId, String fileName, String format, String message) {
        this.datasetId = datasetId;
        this.fileName = fileName;
        this.format = format;
        this.message = message;
    }

    public DatasetImportResponse(String datasetId, String fileName, String format, String message, DatasetSummary summary) {
        this(datasetId, fileName, format, message);
        this.summary = summary;
    }
}