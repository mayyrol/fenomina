package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.PoliticaRequestDTO;
import com.fenomina.master_data_service.dto.response.PoliticaResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface PoliticaService {

    List<PoliticaResponseDTO> findAll();

    PoliticaResponseDTO create(PoliticaRequestDTO request, MultipartFile archivo);

    PoliticaResponseDTO update(Long id, PoliticaRequestDTO request, MultipartFile archivo);

    void delete(Long id);
}