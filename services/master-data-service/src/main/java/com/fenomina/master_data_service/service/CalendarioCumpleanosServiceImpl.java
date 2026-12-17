package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.response.CalendarioCumpleanosResponseDTO;
import com.fenomina.master_data_service.entity.CalendarioCumpleanos;
import com.fenomina.master_data_service.exceptions.InicioArchivoInvalidoException;
import com.fenomina.master_data_service.mappers.CalendarioCumpleanosMapper;
import com.fenomina.master_data_service.repository.CalendarioCumpleanosRepository;
import com.fenomina.master_data_service.util.FileUtils;
import com.fenomina.master_data_service.util.ValidationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarioCumpleanosServiceImpl implements CalendarioCumpleanosService {

    private final CalendarioCumpleanosRepository repository;
    private final CalendarioCumpleanosMapper mapper;
    private final InicioArchivoReemplazo archivos;

    @Override
    @Transactional(readOnly = true)
    public CalendarioCumpleanosResponseDTO obtener() {
        return repository.findFirstByOrderByCalendarioIdAsc()
                .map(mapper::toResponseDTO)
                .orElseGet(() -> new CalendarioCumpleanosResponseDTO(null, null, null));
    }

    @Override
    @Transactional
    public CalendarioCumpleanosResponseDTO guardar(MultipartFile archivo) {
        if (FileUtils.isFileEmpty(archivo)) {
            throw new InicioArchivoInvalidoException(ValidationMessages.FILE_EMPTY);
        }
        if (!"pdf".equals(FileUtils.getFileExtension(archivo.getOriginalFilename()))) {
            throw new InicioArchivoInvalidoException(ValidationMessages.CUMPLEANOS_SOLO_PDF);
        }

        CalendarioCumpleanos entity = repository.findFirstByOrderByCalendarioIdAsc()
                .orElseGet(CalendarioCumpleanos::new);

        entity.setArchivoUrl(archivos.guardar(
                archivo, InicioFileStorageService.CARPETA_CUMPLEANOS, entity.getArchivoUrl()));
        entity.setArchivoNombreOriginal(archivos.nombreOriginal(archivo));

        CalendarioCumpleanos guardado = repository.saveAndFlush(entity);
        log.info("Calendario de cumpleaños actualizado");

        return mapper.toResponseDTO(guardado);
    }
}