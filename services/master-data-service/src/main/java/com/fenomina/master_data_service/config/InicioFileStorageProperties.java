package com.fenomina.master_data_service.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "file.upload-inicio")
@Getter
@Setter
public class InicioFileStorageProperties {

    private String dir = "/app/uploads/inicio";

    private long maxFileSize = 5242880;

    private String[] allowedExtensions = {"pdf", "png", "jpg", "jpeg"};
}