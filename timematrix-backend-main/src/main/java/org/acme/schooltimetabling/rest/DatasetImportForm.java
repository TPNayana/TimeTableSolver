package org.acme.schooltimetabling.rest;

import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

public class DatasetImportForm {
    @RestForm("file")
    public FileUpload file;

    @RestForm("format")
    public String format;
}