package com.fenomina.auth.service;

import com.fenomina.auth.dto.request.ActualizarUsuarioRequestDTO;
import com.fenomina.auth.dto.request.RegistroUsuarioRequestDTO;
import com.fenomina.auth.dto.response.UsuarioResponseDTO;
import com.fenomina.auth.entity.Usuario;
import com.fenomina.auth.enums.TipoAccionAudit;
import com.fenomina.auth.exceptions.AuthException;
import com.fenomina.auth.mappers.UsuarioMapper;
import com.fenomina.auth.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.fenomina.auth.utils.FileUtils;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementación del servicio de gestión de usuarios.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final UsuarioMapper usuarioMapper;
    private final RefreshTokenService refreshTokenService;
    private final UsuarioFotoStorageService fotoStorageService;

    @Override
    @Transactional
    public UsuarioResponseDTO crearUsuario(RegistroUsuarioRequestDTO dto, MultipartFile foto, String ipAddress) {
        // Validar que no exista el username
        if (existeUsername(dto.getUserName())) {
            throw AuthException.usuarioYaExiste(dto.getUserName());
        }

        // Validar que no exista el número de identificación
        if (existeNumeroIdentificacion(dto.getNumIdentiUsuario())) {
            throw AuthException.numeroIdentificacionYaExiste(dto.getNumIdentiUsuario());
        }

        // Crear entidad Usuario
        Usuario usuario = Usuario.builder()
                .userName(dto.getUserName())
                .nombresUsuario(dto.getNombresUsuario())
                .apellidosUsuario(dto.getApellidosUsuario())
                .numIdentiUsuario(dto.getNumIdentiUsuario())
                .cargoUsuario(dto.getCargoUsuario())
                .contrasenaUsuario(passwordEncoder.encode(dto.getContrasenaUsuario()))
                .rolUsuario(dto.getRolUsuario())
                .fkIdEmpresa(dto.getFkIdEmpresa())
                .estadoUsuario(true)
                .intentosFallidosLogin(0)
                .createdAt(LocalDateTime.now())
                .build();
        try {
            Usuario usuarioCreador = obtenerUsuarioActual();
            usuario.setCreatedBy(usuarioCreador.getUsuarioId());
        } catch (Exception e) {
            // Si no hay usuario autenticado (usuario maestro inicial), dejar null
        }

        if (!FileUtils.isFileEmpty(foto)) {
            usuario.setFotoUrl(fotoStorageService.storeFile(foto));
        }

        Usuario usuarioGuardado = usuarioRepository.save(usuario);

        // Obtener usuario creador
        Usuario usuarioCreador = obtenerUsuarioActual();

        // Registrar en auditoría
        auditLogService.registrarCreacionUsuario(usuarioCreador, usuarioGuardado, ipAddress);

        log.info("Usuario creado exitosamente: {}", usuarioGuardado.getUserName());

        return usuarioMapper.toResponseDTO(usuarioGuardado);
    }

    @Override
    public Resource obtenerFoto(Usuario usuario) {
        if (usuario.getFotoUrl() == null) {
            throw AuthException.fotoNoEncontrada();
        }
        return fotoStorageService.loadFileAsResource(usuario.getFotoUrl());
    }

    @Override
    public Usuario obtenerUsuarioPorUsername(String username) {
        return usuarioRepository.findByUserNameAndNotDeleted(username)
                .orElseThrow(() -> AuthException.usuarioNoEncontrado(username));
    }

    @Override
    public Usuario obtenerUsuarioPorId(Long id) {
        return usuarioRepository.findByIdAndNotDeleted(id)
                .orElseThrow(() -> AuthException.usuarioNoEncontrado("ID: " + id));
    }

    @Override
    public List<UsuarioResponseDTO> listarUsuarios() {
        List<Usuario> usuarios = usuarioRepository.findAllActive();
        return usuarios.stream()
                .map(usuarioMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UsuarioResponseDTO actualizarUsuario(Long id, ActualizarUsuarioRequestDTO dto, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        StringBuilder cambios = new StringBuilder();

        // Actualizar campos
        if (dto.getNombresUsuario() != null && !dto.getNombresUsuario().equals(usuario.getNombresUsuario())) {
            cambios.append("nombres: ").append(usuario.getNombresUsuario())
                    .append(" → ").append(dto.getNombresUsuario()).append("; ");
            usuario.setNombresUsuario(dto.getNombresUsuario());
        }

        if (dto.getApellidosUsuario() != null && !dto.getApellidosUsuario().equals(usuario.getApellidosUsuario())) {
            cambios.append("apellidos: ").append(usuario.getApellidosUsuario())
                    .append(" → ").append(dto.getApellidosUsuario()).append("; ");
            usuario.setApellidosUsuario(dto.getApellidosUsuario());
        }

        if (dto.getCargoUsuario() != null && !dto.getCargoUsuario().equals(usuario.getCargoUsuario())) {
            cambios.append("cargo: ").append(usuario.getCargoUsuario())
                    .append(" → ").append(dto.getCargoUsuario()).append("; ");
            usuario.setCargoUsuario(dto.getCargoUsuario());
        }

        if (dto.getRolUsuario() != null && !dto.getRolUsuario().equals(usuario.getRolUsuario())) {
            cambios.append("rol: ").append(usuario.getRolUsuario())
                    .append(" → ").append(dto.getRolUsuario()).append("; ");
            usuario.setRolUsuario(dto.getRolUsuario());
        }

        if (dto.getFkIdEmpresa() == null && usuario.getFkIdEmpresa() != null) {
            cambios.append("empresaId: ").append(usuario.getFkIdEmpresa()).append(" → null; ");
            usuario.setFkIdEmpresa(null);
        } else if (dto.getFkIdEmpresa() != null && !dto.getFkIdEmpresa().equals(usuario.getFkIdEmpresa())) {
            cambios.append("empresaId: ").append(usuario.getFkIdEmpresa())
                    .append(" → ").append(dto.getFkIdEmpresa()).append("; ");
            usuario.setFkIdEmpresa(dto.getFkIdEmpresa());
        }

        usuario.setUpdatedAt(LocalDateTime.now());

        Usuario usuarioEditor = obtenerUsuarioActual();
        usuario.setUpdatedBy(usuarioEditor.getUsuarioId());

        Usuario usuarioActualizado = usuarioRepository.save(usuario);

        // Registrar en auditoría
        auditLogService.registrarActualizacionUsuario(
                usuarioEditor,
                usuarioActualizado,
                ipAddress,
                cambios.toString()
        );

        log.info("Usuario actualizado: {} - Cambios: {}", usuario.getUserName(), cambios);

        return usuarioMapper.toResponseDTO(usuarioActualizado);
    }
    @Override
    public UsuarioResponseDTO obtenerUsuarioDTOPorId(Long id) {
        Usuario usuario = obtenerUsuarioPorId(id);
        return usuarioMapper.toResponseDTO(usuario);
    }

    @Transactional
    public void guardarUsuario(Usuario usuario) {
        Usuario saved = usuarioRepository.save(usuario);
        usuarioRepository.flush();

        log.info("GUARDADO EN BD - ID: {}, Intentos: {}, Bloqueado: {}",
                saved.getUsuarioId(),
                saved.getIntentosFallidosLogin(),
                saved.getBloqueadoLogin());
    }


  /*
    @Override
    @Transactional
    public void desbloquearUsuario(Long id, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        if (usuario.estaActivo()) {
            log.warn("Intento de desbloquear usuario que no está bloqueado: {}", usuario.getUserName());
            return; // No hacer nada si ya está activo
        }

        usuario.desbloquear();
        usuarioRepository.save(usuario);

        // Registrar en auditoría
        Usuario usuarioDesbloqueador = obtenerUsuarioActual();
        auditLogService.registrarDesbloqueoUsuario(usuarioDesbloqueador, usuario, ipAddress);

        log.info("Usuario desbloqueado manualmente: {} por {}",
                usuario.getUserName(), usuarioDesbloqueador.getUserName());
    }
    */

    @Override
    public boolean existeUsername(String username) {
        return usuarioRepository.existsByUserName(username);
    }

    @Override
    public boolean existeNumeroIdentificacion(String numIdentificacion) {
        return usuarioRepository.existsByNumIdentiUsuario(numIdentificacion);
    }

    private Usuario obtenerUsuarioActual() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return obtenerUsuarioPorUsername(username);
    }
    /*
    ESPACIO
     */
    @Override
    @Transactional
    public void activarUsuario(Long id, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        if (usuario.getEstadoUsuario()) {
            log.warn("Usuario ya está activo: {}", usuario.getUserName());
            return;
        }

        usuario.activar();
        usuarioRepository.save(usuario);

        Usuario usuarioAdmin = obtenerUsuarioActual();
        auditLogService.registrarAccion(
                TipoAccionAudit.USER_UPDATED,
                usuarioAdmin.getUsuarioId(),
                usuarioAdmin.getUserName(),
                ipAddress,
                String.format("Usuario %s activado", usuario.getUserName())
        );

        log.info("Usuario activado: {} por {}", usuario.getUserName(), usuarioAdmin.getUserName());
    }

    @Override
    @Transactional
    public void inactivarUsuario(Long id, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        if (!usuario.getEstadoUsuario()) {
            log.warn("Usuario ya está inactivo: {}", usuario.getUserName());
            return;
        }

        usuario.inactivar();
        usuarioRepository.save(usuario);

        // Revocar todos sus tokens
        refreshTokenService.revokeAllUserTokens(usuario.getUsuarioId());

        Usuario usuarioAdmin = obtenerUsuarioActual();
        auditLogService.registrarAccion(
                TipoAccionAudit.USER_UPDATED,
                usuarioAdmin.getUsuarioId(),
                usuarioAdmin.getUserName(),
                ipAddress,
                String.format("Usuario %s inactivado", usuario.getUserName())
        );

        log.info("Usuario inactivado: {} por {}", usuario.getUserName(), usuarioAdmin.getUserName());
    }

    @Override
    @Transactional
    public void desbloquearLoginUsuario(Long id, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        if (!usuario.getBloqueadoLogin()) {
            log.warn("Usuario no está bloqueado: {}", usuario.getUserName());
            return;
        }

        usuario.desbloquearLogin();
        usuarioRepository.save(usuario);

        Usuario usuarioAdmin = obtenerUsuarioActual();
        auditLogService.registrarDesbloqueoUsuario(usuarioAdmin, usuario, ipAddress);

        log.info("Login desbloqueado para usuario: {} por {}", usuario.getUserName(), usuarioAdmin.getUserName());
    }

    @Override
    @Transactional
    public UsuarioResponseDTO actualizarFoto(Long id, MultipartFile foto, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);
        String fotoAnterior = usuario.getFotoUrl();

        usuario.setFotoUrl(fotoStorageService.storeFile(foto));
        fotoStorageService.deleteFileAfterCommit(fotoAnterior);

        String cambio = fotoAnterior == null ? "foto de perfil agregada" : "foto de perfil actualizada";

        return usuarioMapper.toResponseDTO(guardarCambioFoto(usuario, cambio, ipAddress));
    }

    @Override
    @Transactional
    public void eliminarFoto(Long id, String ipAddress) {
        Usuario usuario = obtenerUsuarioPorId(id);

        if (usuario.getFotoUrl() == null) {
            throw AuthException.fotoNoEncontrada();
        }

        fotoStorageService.deleteFileAfterCommit(usuario.getFotoUrl());
        usuario.setFotoUrl(null);

        guardarCambioFoto(usuario, "foto de perfil eliminada", ipAddress);
    }

    private Usuario guardarCambioFoto(Usuario usuario, String cambio, String ipAddress) {
        Usuario usuarioEditor = obtenerUsuarioActual();

        usuario.setUpdatedAt(LocalDateTime.now());
        usuario.setUpdatedBy(usuarioEditor.getUsuarioId());

        Usuario usuarioActualizado = usuarioRepository.save(usuario);

        auditLogService.registrarActualizacionUsuario(usuarioEditor, usuarioActualizado, ipAddress, cambio);

        log.info("Usuario {}: {}", usuarioActualizado.getUserName(), cambio);

        return usuarioActualizado;
    }

}



