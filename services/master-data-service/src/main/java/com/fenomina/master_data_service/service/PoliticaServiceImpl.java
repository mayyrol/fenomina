package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.PoliticaRequestDTO;
import com.fenomina.master_data_service.dto.response.PoliticaResponseDTO;
import com.fenomina.master_data_service.entity.PoliticaEmpresarial;
import com.fenomina.master_data_service.enums.TipoPolitica;
import com.fenomina.master_data_service.exceptions.PoliticaNotFoundException;
import com.fenomina.master_data_service.mappers.PoliticaMapper;
import com.fenomina.master_data_service.repository.PoliticaEmpresarialRepository;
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
public class PoliticaServiceImpl implements PoliticaService {

    private final PoliticaEmpresarialRepository repository;
    private final PoliticaMapper mapper;
    private final InicioArchivoReemplazo archivos;

    @Override
    @Transactional(readOnly = true)
    public List<PoliticaResponseDTO> findAll() {
        return repository.findAllActive().stream()
                .map(mapper::toResponseDTO)
                .toList();
    }

    @Override
    @Transactional
    public PoliticaResponseDTO create(PoliticaRequestDTO request, MultipartFile archivo) {
        PoliticaEmpresarial entity = mapper.toEntity(request);
        entity.setTipo(TipoPolitica.OTRO);
        adjuntar(entity, archivo);

        PoliticaEmpresarial guardada = repository.saveAndFlush(entity);
        log.info("Política creada con ID: {}", guardada.getPoliticaId());

        return mapper.toResponseDTO(guardada);
    }

    @Override
    @Transactional
    public PoliticaResponseDTO update(Long id, PoliticaRequestDTO request, MultipartFile archivo) {
        PoliticaEmpresarial entity = repository.findByIdActive(id)
                .orElseThrow(() -> new PoliticaNotFoundException(ValidationMessages.POLITICA_NOT_FOUND));

        mapper.updateEntityFromDTO(request, entity);
        adjuntar(entity, archivo);

        PoliticaEmpresarial guardada = repository.saveAndFlush(entity);
        log.info("Política actualizada: {}", id);

        return mapper.toResponseDTO(guardada);
    }

    private void adjuntar(PoliticaEmpresarial entity, MultipartFile archivo) {
        if (FileUtils.isFileEmpty(archivo)) {
            return;
        }
        entity.setArchivoUrl(archivos.guardar(
                archivo, InicioFileStorageService.CARPETA_POLITICAS, entity.getArchivoUrl()));
        entity.setArchivoNombreOriginal(archivos.nombreOriginal(archivo));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PoliticaEmpresarial entity = repository.findByIdActive(id)
                .orElseThrow(() -> new PoliticaNotFoundException(ValidationMessages.POLITICA_NOT_FOUND));

        if (entity.getTipo() != TipoPolitica.OTRO) {
            throw new IllegalStateException(ValidationMessages.POLITICA_NO_ELIMINABLE);
        }

        archivos.eliminarTrasCommit(entity.getArchivoUrl());
        entity.setArchivoUrl(null);
        entity.setArchivoNombreOriginal(null);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);

        log.info("Política eliminada: {}", id);
    }
}