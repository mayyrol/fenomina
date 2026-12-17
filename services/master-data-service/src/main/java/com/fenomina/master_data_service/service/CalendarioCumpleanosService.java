package com.fenomina.master_data_service.service;

import com.fenomina.master_data_service.dto.response.CalendarioCumpleanosResponseDTO;
import org.springframework.web.multipart.MultipartFile;

public interface CalendarioCumpleanosService {

    CalendarioCumpleanosResponseDTO obtener();

    CalendarioCumpleanosResponseDTO guardar(MultipartFile archivo);
}