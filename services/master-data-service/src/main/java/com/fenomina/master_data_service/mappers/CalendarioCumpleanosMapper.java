package com.fenomina.master_data_service.mappers;

import com.fenomina.master_data_service.dto.response.CalendarioCumpleanosResponseDTO;
import com.fenomina.master_data_service.entity.CalendarioCumpleanos;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CalendarioCumpleanosMapper {

    @Mapping(target = "archivoNombre", source = "archivoNombreOriginal")
    @Mapping(target = "fechaActualizacion",
            expression = "java(entity.getUpdatedAt() != null ? entity.getUpdatedAt() : entity.getCreatedAt())")
    CalendarioCumpleanosResponseDTO toResponseDTO(CalendarioCumpleanos entity);
}