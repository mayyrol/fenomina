package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.config.InicioFileStorageProperties;
import com.fenomina.master_data_service.exceptions.FileStorageException;
import com.fenomina.master_data_service.exceptions.InicioArchivoInvalidoException;
import com.fenomina.master_data_service.exceptions.InicioArchivoNotFoundException;
import com.fenomina.master_data_service.util.FileUtils;
import com.fenomina.master_data_service.util.ValidationMessages;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Service
@Slf4j
public class InicioFileStorageServiceImpl implements InicioFileStorageService {

    private static final List<String> SUBCARPETAS = List.of(
            CARPETA_FECHAS, CARPETA_POLITICAS, CARPETA_CUMPLEANOS, CARPETA_FORO);

    private final InicioFileStorageProperties properties;
    private final Path baseDir;

    public InicioFileStorageServiceImpl(InicioFileStorageProperties properties) {
        this.properties = properties;
        this.baseDir = Paths.get(properties.getDir()).toAbsolutePath().normalize();

        try {
            for (String subcarpeta : SUBCARPETAS) {
                Files.createDirectories(baseDir.resolve(subcarpeta));
            }
            log.info("Directorio de archivos de Inicio verificado: {}", baseDir);
        } catch (IOException ex) {
            throw new FileStorageException("No se pudo crear el directorio de almacenamiento", ex);
        }
    }

    @Override
    public String storeFile(MultipartFile file, String subcarpeta) {
        validar(file);

        String nombre = FileUtils.generateUniqueFilename(file.getOriginalFilename());
        String ruta = subcarpeta + "/" + nombre;
        Path destino = resolver(ruta);

        try (InputStream entrada = file.getInputStream()) {
            Files.copy(entrada, destino);
            log.info("Archivo de Inicio almacenado: {}", ruta);
            return ruta;
        } catch (IOException ex) {
            log.error("Error al almacenar archivo en {}", ruta, ex);
            throw new FileStorageException(ValidationMessages.FILE_UPLOAD_ERROR, ex);
        }
    }

    @Override
    public Resource loadFileAsResource(String ruta) {
        Path archivo = resolver(ruta);

        if (!Files.isRegularFile(archivo) || !Files.isReadable(archivo)) {
            throw new InicioArchivoNotFoundException(ValidationMessages.INICIO_ARCHIVO_NO_ENCONTRADO);
        }

        try {
            return new UrlResource(archivo.toUri());
        } catch (MalformedURLException ex) {
            throw new InicioArchivoNotFoundException(ValidationMessages.INICIO_ARCHIVO_NO_ENCONTRADO);
        }
    }

    @Override
    public void deleteFile(String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return;
        }

        try {
            Files.deleteIfExists(resolver(ruta));
            log.info("Archivo de Inicio eliminado: {}", ruta);
        } catch (IOException ex) {
            // No se interrumpe la operación: solo queda un archivo huérfano
            log.warn("No se pudo eliminar el archivo {}", ruta, ex);
        }
    }

    private void validar(MultipartFile file) {
        if (FileUtils.isFileEmpty(file)) {
            throw new InicioArchivoInvalidoException(ValidationMessages.FILE_EMPTY);
        }
        if (!FileUtils.isFileSizeValid(file, properties.getMaxFileSize())) {
            throw new InicioArchivoInvalidoException(
                    ValidationMessages.FILE_TOO_LARGE + " (máximo: " +
                            (properties.getMaxFileSize() / 1024 / 1024) + " MB)");
        }
        String nombre = file.getOriginalFilename();
        if (nombre == null || !FileUtils.hasAllowedExtension(nombre, properties.getAllowedExtensions())) {
            throw new InicioArchivoInvalidoException(
                    ValidationMessages.FILE_INVALID_EXTENSION +
                            String.join(", ", properties.getAllowedExtensions()));
        }
    }

    private Path resolver(String ruta) {
        Path resuelta = baseDir.resolve(ruta).normalize();

        if (!resuelta.startsWith(baseDir) || resuelta.equals(baseDir)) {
            throw new InicioArchivoInvalidoException(ValidationMessages.INICIO_ARCHIVO_RUTA_INVALIDA);
        }
        return resuelta;
    }
}