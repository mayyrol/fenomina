package com.fenomina.master_data_service.mappers;

import com.fenomina.master_data_service.dto.request.PoliticaRequestDTO;
import com.fenomina.master_data_service.dto.response.PoliticaResponseDTO;
import com.fenomina.master_data_service.entity.PoliticaEmpresarial;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
        componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface PoliticaMapper {

    @Mapping(target = "politicaId", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    @Mapping(target = "archivoUrl", ignore = true)
    @Mapping(target = "archivoNombreOriginal", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    PoliticaEmpresarial toEntity(PoliticaRequestDTO dto);

    @Mapping(target = "id", source = "politicaId")
    @Mapping(target = "archivoNombre", source = "archivoNombreOriginal")
    @Mapping(target = "fechaActualizacion",
            expression = "java(entity.getUpdatedAt() != null ? entity.getUpdatedAt() : entity.getCreatedAt())")
    PoliticaResponseDTO toResponseDTO(PoliticaEmpresarial entity);

    @Mapping(target = "politicaId", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    @Mapping(target = "archivoUrl", ignore = true)
    @Mapping(target = "archivoNombreOriginal", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromDTO(PoliticaRequestDTO dto, @MappingTarget PoliticaEmpresarial entity);
}