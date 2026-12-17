package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.FechaImportanteRequestDTO;
import com.fenomina.master_data_service.dto.response.FechaImportanteResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FechaImportanteService {

    List<FechaImportanteResponseDTO> findAll();

    FechaImportanteResponseDTO create(FechaImportanteRequestDTO request, MultipartFile archivo);

    FechaImportanteResponseDTO update(Long id, FechaImportanteRequestDTO request, MultipartFile archivo);

    void delete(Long id);
}