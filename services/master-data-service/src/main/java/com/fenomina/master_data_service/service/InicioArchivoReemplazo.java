package com.fenomina.master_data_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Component
@RequiredArgsConstructor
public class InicioArchivoReemplazo {

    private static final int MAX_NOMBRE = 255;

    private final InicioFileStorageService storageService;

    public String guardar(MultipartFile archivo, String carpeta, String rutaAnterior) {
        String rutaNueva = storageService.storeFile(archivo, carpeta);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    storageService.deleteFile(rutaAnterior);
                } else if (status == STATUS_ROLLED_BACK) {
                    storageService.deleteFile(rutaNueva);
                }
            }
        });

        return rutaNueva;
    }

    public String nombreOriginal(MultipartFile archivo) {
        String nombre = archivo.getOriginalFilename();
        // Se conserva el final para no perder la extensión
        return nombre.length() <= MAX_NOMBRE ? nombre : nombre.substring(nombre.length() - MAX_NOMBRE);
    }

    public void eliminarTrasCommit(String ruta) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storageService.deleteFile(ruta);
            }
        });
    }
}