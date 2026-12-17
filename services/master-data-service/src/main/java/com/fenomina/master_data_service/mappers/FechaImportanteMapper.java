package com.fenomina.master_data_service.mappers;

import com.fenomina.master_data_service.dto.request.FechaImportanteRequestDTO;
import com.fenomina.master_data_service.dto.response.FechaImportanteResponseDTO;
import com.fenomina.master_data_service.entity.FechaImportante;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
        componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface FechaImportanteMapper {

    @Mapping(target = "fechaImportanteId", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    @Mapping(target = "archivoUrl", ignore = true)
    @Mapping(target = "archivoNombreOriginal", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    FechaImportante toEntity(FechaImportanteRequestDTO dto);

    @Mapping(target = "id", source = "fechaImportanteId")
    @Mapping(target = "archivoNombre", source = "archivoNombreOriginal")
    @Mapping(target = "fechaActualizacion",
            expression = "java(entity.getUpdatedAt() != null ? entity.getUpdatedAt() : entity.getCreatedAt())")
    FechaImportanteResponseDTO toResponseDTO(FechaImportante entity);

    @Mapping(target = "fechaImportanteId", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    @Mapping(target = "archivoUrl", ignore = true)
    @Mapping(target = "archivoNombreOriginal", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromDTO(FechaImportanteRequestDTO dto, @MappingTarget FechaImportante entity);
}