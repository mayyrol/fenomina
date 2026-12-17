package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.PublicacionForoRequestDTO;
import com.fenomina.master_data_service.dto.response.PublicacionForoResponseDTO;
import com.fenomina.master_data_service.entity.PublicacionForo;
import com.fenomina.master_data_service.exceptions.PublicacionForoNotFoundException;
import com.fenomina.master_data_service.mappers.PublicacionForoMapper;
import com.fenomina.master_data_service.repository.PublicacionForoRepository;
import com.fenomina.master_data_service.util.FileUtils;
import com.fenomina.master_data_service.util.ValidationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PublicacionForoServiceImpl implements PublicacionForoService {

    private static final int MAX_SIZE = 50;

    private final PublicacionForoRepository repository;
    private final PublicacionForoMapper mapper;
    private final InicioArchivoReemplazo archivos;

    @Override
    @Transactional(readOnly = true)
    public Page<PublicacionForoResponseDTO> findAll(String periodo, int page, int size) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime desde = LocalDateTime.of(1970, 1, 1, 0, 0);
        LocalDateTime hasta = ahora.plusDays(1);

        if (periodo != null && !periodo.isBlank()) {
            switch (periodo) {
                case "7dias" -> desde = ahora.minusDays(7);
                case "15dias" -> desde = ahora.minusDays(15);
                case "1mes" -> {
                    desde = ahora.minusDays(30);
                    hasta = ahora.minusDays(15);
                }
                case "antiguo" -> hasta = ahora.minusDays(30);
                default -> throw new IllegalArgumentException(ValidationMessages.FORO_PERIODO_INVALIDO);
            }
        }

        PageRequest pagina = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE));

        return repository.findActiveBetween(desde, hasta, pagina)
                .map(mapper::toResponseDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public PublicacionForoResponseDTO findById(Long id) {
        return repository.findByIdActive(id)
                .map(mapper::toResponseDTO)
                .orElseThrow(() -> new PublicacionForoNotFoundException(ValidationMessages.FORO_NOT_FOUND));
    }

    @Override
    @Transactional
    public PublicacionForoResponseDTO create(PublicacionForoRequestDTO request, MultipartFile archivo) {
        PublicacionForo entity = mapper.toEntity(request);

        if (!FileUtils.isFileEmpty(archivo)) {
            entity.setArchivoUrl(archivos.guardar(archivo, InicioFileStorageService.CARPETA_FORO, null));
            entity.setArchivoNombreOriginal(archivos.nombreOriginal(archivo));
        }

        PublicacionForo guardada = repository.saveAndFlush(entity);
        log.info("Publicación de foro creada con ID: {}", guardada.getPublicacionId());

        return mapper.toResponseDTO(guardada);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        PublicacionForo entity = repository.findByIdActive(id)
                .orElseThrow(() -> new PublicacionForoNotFoundException(ValidationMessages.FORO_NOT_FOUND));

        archivos.eliminarTrasCommit(entity.getArchivoUrl());
        entity.setArchivoUrl(null);
        entity.setArchivoNombreOriginal(null);
        entity.setDeletedAt(LocalDateTime.now());
        repository.save(entity);

        log.info("Publicación de foro eliminada: {}", id);
    }
}