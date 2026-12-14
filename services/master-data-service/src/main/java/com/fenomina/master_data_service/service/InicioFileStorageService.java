package com.fenomina.master_data_service.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface InicioFileStorageService {

    String CARPETA_FECHAS = "fechas";
    String CARPETA_POLITICAS = "politicas";
    String CARPETA_CUMPLEANOS = "cumpleanos";
    String CARPETA_FORO = "foro";

    String storeFile(MultipartFile file, String subcarpeta);

    Resource loadFileAsResource(String ruta);

    void deleteFile(String ruta);
}