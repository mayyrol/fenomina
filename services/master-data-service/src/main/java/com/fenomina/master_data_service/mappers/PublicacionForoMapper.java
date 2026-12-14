package com.fenomina.master_data_service.mappers;

import com.fenomina.master_data_service.dto.request.PublicacionForoRequestDTO;
import com.fenomina.master_data_service.dto.response.PublicacionForoResponseDTO;
import com.fenomina.master_data_service.entity.PublicacionForo;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PublicacionForoMapper {

    @Mapping(target = "publicacionId", ignore = true)
    @Mapping(target = "archivoUrl", ignore = true)
    @Mapping(target = "archivoNombreOriginal", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    PublicacionForo toEntity(PublicacionForoRequestDTO dto);

    @Mapping(target = "id", source = "publicacionId")
    @Mapping(target = "archivoNombre", source = "archivoNombreOriginal")
    @Mapping(target = "fechaPublicacion", source = "createdAt")
    PublicacionForoResponseDTO toResponseDTO(PublicacionForo entity);
}