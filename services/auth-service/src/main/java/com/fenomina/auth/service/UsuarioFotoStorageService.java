package com.fenomina.auth.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface UsuarioFotoStorageService {

    String storeFile(MultipartFile file);

    Resource loadFileAsResource(String nombre);

    void deleteFileAfterCommit(String nombre);
}