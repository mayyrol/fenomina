package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.request.PublicacionForoRequestDTO;
import com.fenomina.master_data_service.dto.response.PublicacionForoResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

public interface PublicacionForoService {

    Page<PublicacionForoResponseDTO> findAll(String periodo, int page, int size);

    PublicacionForoResponseDTO findById(Long id);

    PublicacionForoResponseDTO create(PublicacionForoRequestDTO request, MultipartFile archivo);

    void delete(Long id);
}