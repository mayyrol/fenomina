package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.FechaImportanteRequestDTO;
import com.fenomina.master_data_service.dto.response.FechaImportanteResponseDTO;
import com.fenomina.master_data_service.entity.FechaImportante;
import com.fenomina.master_data_service.enums.TipoFechaImportante;
import com.fenomina.master_data_service.exceptions.FechaImportanteNotFoundException;
import com.fenomina.master_data_service.mappers.FechaImportanteMapper;
import com.fenomina.master_data_service.repository.FechaImportanteRepository;
import com.fenomina.master_data_service.util.FileUtils;
import com.fenomina.master_data_service.util.ValidationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class FechaImportanteServiceImpl implements FechaImportanteService {

    private final FechaImportanteRepository repository;
    private final FechaImportanteMapper mapper;
    private final InicioArchivoReemplazo archivos;

    @Override
    @Transactional(readOnly = true)
    public List<FechaImportanteResponseDTO> findAll() {
        return repository.findAllActive().stream()
                .map(mapper::toResponseDTO)
                .toList();
    }

    @Override
    @Transactional
    public FechaImportanteResponseDTO create(FechaImportanteRequestDTO request, MultipartFile archivo) {
        FechaImportante entity = mapper.toEntity(request);
        entity.setTipo(TipoFechaImportante.OTRO);
        adjuntar(entity, archivo);

        FechaImportante guardada = repository.saveAndFlush(entity);
        log.info("Fecha importante creada con ID: {}", guardada.getFechaImportanteId());

        return mapper.toResponseDTO(guardada);
    }

    @Override
    @Transactional
    public FechaImportanteResponseDTO update(Long id, FechaImportanteRequestDTO request, MultipartFile archivo) {
        FechaImportante entity = repository.findByIdActive(id)
                .orElseThrow(() -> new FechaImportanteNotFoundException(ValidationMessages.FECHA_NOT_FOUND));

        mapper.updateEntityFromDTO(request, entity);
        adjuntar(entity, archivo);

        FechaImportante guardada = repository.saveAndFlush(entity);
        log.info("Fecha importante actualizada: {}", id);

        return mapper.toResponseDTO(guardada);
    }

    private void adjuntar(FechaImportante entity, MultipartFile archivo) {
        if (FileUtils.isFileEmpty(archivo)) {
            return;
        }
        entity.setArchivoUrl(archivos.guardar(
                archivo, InicioFileStorageService.CARPETA_FECHAS, entity.getArchivoUrl()));
        entity.setArchivoNombreOriginal(archivos.nombreOriginal(archivo));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        FechaImportante entity = repository.findByIdActive(id)
                .orElseThrow(() -> new FechaImportanteNotFoundException(ValidationMessages.FECHA_NOT_FOUND));

        if (entity.getTipo() != TipoFechaImportante.OTRO) {
            throw new IllegalStateException(ValidationMessages.FECHA_NO_ELIMINABLE);
        }

        archivos.eliminarTrasCommit(entity.getArchivoUrl());
        entity.setArchivoUrl(null);
        entity.setArchivoNombreOriginal(null);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);

        log.info("Fecha importante eliminada: {}", id);
    }
}