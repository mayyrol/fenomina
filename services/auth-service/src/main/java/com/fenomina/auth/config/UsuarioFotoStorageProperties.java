package com.fenomina.auth.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "file.upload-usuario")
@Getter
@Setter
public class UsuarioFotoStorageProperties {

    private String dir = "/app/uploads/usuarios";

    private long maxFileSize = 5242880;

    private String[] allowedExtensions = {"png", "jpg", "jpeg"};
}