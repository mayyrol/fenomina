package com.fenomina.auth.service;

import com.fenomina.auth.config.UsuarioFotoStorageProperties;
import com.fenomina.auth.exceptions.AuthException;
import com.fenomina.auth.utils.FileUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@Slf4j
public class UsuarioFotoStorageServiceImpl implements UsuarioFotoStorageService {

    private final UsuarioFotoStorageProperties properties;
    private final Path baseDir;

    public UsuarioFotoStorageServiceImpl(UsuarioFotoStorageProperties properties) {
        this.properties = properties;
        this.baseDir = Paths.get(properties.getDir()).toAbsolutePath().normalize();

        try {
            Files.createDirectories(baseDir);
            log.info("Directorio de fotos de perfil verificado: {}", baseDir);
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo crear el directorio de fotos de perfil", ex);
        }
    }

    @Override
    public String storeFile(MultipartFile file) {
        validar(file);

        String nombre = FileUtils.generateUniqueFilename(file.getOriginalFilename());

        try (InputStream entrada = file.getInputStream()) {
            Files.copy(entrada, resolver(nombre));
        } catch (IOException ex) {
            log.error("Error al almacenar la foto {}", nombre, ex);
            throw AuthException.errorAlmacenamiento();
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    eliminar(nombre);
                }
            }
        });

        log.info("Foto de perfil almacenada: {}", nombre);
        return nombre;
    }

    @Override
    public Resource loadFileAsResource(String nombre) {
        Path archivo = resolver(nombre);

        if (!Files.isRegularFile(archivo) || !Files.isReadable(archivo)) {
            throw AuthException.fotoNoEncontrada();
        }
        return new FileSystemResource(archivo);
    }

    @Override
    public void deleteFileAfterCommit(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eliminar(nombre);
            }
        });
    }

    private void eliminar(String nombre) {
        try {
            Files.deleteIfExists(resolver(nombre));
            log.info("Foto de perfil eliminada: {}", nombre);
        } catch (IOException ex) {
            // No se interrumpe la operación: solo queda un archivo huérfano
            log.warn("No se pudo eliminar la foto {}", nombre, ex);
        }
    }

    private void validar(MultipartFile file) {
        if (FileUtils.isFileEmpty(file)) {
            throw AuthException.archivoInvalido("El archivo está vacío");
        }
        if (!FileUtils.isFileSizeValid(file, properties.getMaxFileSize())) {
            throw AuthException.archivoInvalido("El archivo excede el tamaño máximo de "
                    + (properties.getMaxFileSize() / 1024 / 1024) + " MB");
        }
        if (!FileUtils.hasAllowedExtension(file.getOriginalFilename(), properties.getAllowedExtensions())) {
            throw AuthException.archivoInvalido("Extensión no permitida. Use: "
                    + String.join(", ", properties.getAllowedExtensions()));
        }
    }

    private Path resolver(String nombre) {
        Path resuelta = baseDir.resolve(nombre).normalize();

        if (!resuelta.startsWith(baseDir) || resuelta.equals(baseDir)) {
            throw AuthException.fotoNoEncontrada();
        }
        return resuelta;
    }
}