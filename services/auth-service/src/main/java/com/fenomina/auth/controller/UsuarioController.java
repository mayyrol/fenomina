package com.fenomina.auth.controller;

import com.fenomina.auth.dto.request.ActualizarUsuarioRequestDTO;
import com.fenomina.auth.dto.request.RegistroUsuarioRequestDTO;
import com.fenomina.auth.dto.response.MessageResponseDTO;
import com.fenomina.auth.dto.response.UsuarioResponseDTO;
import com.fenomina.auth.service.UsuarioService;
import com.fenomina.auth.utils.IpUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.fenomina.auth.entity.Usuario;
import com.fenomina.auth.security.CustomUserDetails;
import com.fenomina.auth.utils.FileUtils;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Controlador de gestión de usuarios.
 * Todos los endpoints requieren rol SUPER_ADMIN.
 */
@RestController
@RequestMapping("/auth/usuarios")
@RequiredArgsConstructor
@Slf4j
public class UsuarioController {

    private final UsuarioService usuarioService;

    /**
     * Crear nuevo usuario.
     * Solo SUPER_ADMIN puede crear usuarios.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> crearUsuario(
            @Valid @RequestBody RegistroUsuarioRequestDTO registroDTO,
            HttpServletRequest request) {

        return crear(registroDTO, null, request);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> crearUsuarioConFoto(
            @RequestPart("datos") @Valid RegistroUsuarioRequestDTO registroDTO,
            @RequestPart(value = "foto", required = false) MultipartFile foto,
            HttpServletRequest request) {

        return crear(registroDTO, foto, request);
    }

    /**
     * Foto del usuario autenticado. Disponible para cualquier rol.
     */
    @GetMapping("/me/foto")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> obtenerMiFoto(
            @AuthenticationPrincipal CustomUserDetails principal) {

        return responderFoto(principal.getUsuario());
    }

    @GetMapping("/{id}/foto")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Resource> obtenerFoto(@PathVariable("id") Long id) {
        return responderFoto(usuarioService.obtenerUsuarioPorId(id));
    }

    /**
     * Listar todos los usuarios activos.
     */
    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<UsuarioResponseDTO>> listarUsuarios() {

        log.debug("Listando todos los usuarios");

        List<UsuarioResponseDTO> usuarios = usuarioService.listarUsuarios();

        return ResponseEntity.ok(usuarios);
    }

    /**
     * Obtener un usuario por ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> obtenerUsuario(@PathVariable("id") Long id) {
        log.debug("Obteniendo usuario ID: {}", id);
        return ResponseEntity.ok(usuarioService.obtenerUsuarioDTOPorId(id));
    }

    /**
     * Actualizar un usuario existente.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> actualizarUsuario(
            @PathVariable Long id,
            @Valid @RequestBody ActualizarUsuarioRequestDTO actualizarDTO,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);

        log.info("Actualizando usuario ID: {} desde IP: {}", id, ipAddress);

        UsuarioResponseDTO response = usuarioService.actualizarUsuario(id, actualizarDTO, ipAddress);

        return ResponseEntity.ok(response);
    }

    /**
     * Activa un usuario (lo habilita para login)
     */
    @PatchMapping("/{id}/activar")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MessageResponseDTO> activarUsuario(
            @PathVariable Long id,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);
        log.info("Activando usuario ID: {} desde IP: {}", id, ipAddress);

        usuarioService.activarUsuario(id, ipAddress);

        return ResponseEntity.ok(new MessageResponseDTO("Usuario activado exitosamente"));
    }

    /**
     * Inactiva un usuario (lo deshabilita para login)
     */
    @PatchMapping("/{id}/inactivar")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MessageResponseDTO> inactivarUsuario(
            @PathVariable Long id,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);
        log.info("Inactivando usuario ID: {} desde IP: {}", id, ipAddress);

        usuarioService.inactivarUsuario(id, ipAddress);

        return ResponseEntity.ok(new MessageResponseDTO("Usuario inactivado exitosamente"));
    }

    /**
     * Desbloquea el login de un usuario (resetea intentos fallidos)
     */
    @PatchMapping("/{id}/desbloquear-login")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<MessageResponseDTO> desbloquearLogin(
            @PathVariable Long id,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);
        log.info("Desbloqueando login de usuario ID: {} desde IP: {}", id, ipAddress);

        usuarioService.desbloquearLoginUsuario(id, ipAddress);

        return ResponseEntity.ok(new MessageResponseDTO("Login desbloqueado exitosamente"));
    }

    @PutMapping(value = "/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UsuarioResponseDTO> actualizarFoto(
            @PathVariable("id") Long id,
            @RequestPart("foto") MultipartFile foto,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);
        log.info("Actualizando foto del usuario ID: {} desde IP: {}", id, ipAddress);

        return ResponseEntity.ok(usuarioService.actualizarFoto(id, foto, ipAddress));
    }

    @DeleteMapping("/{id}/foto")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> eliminarFoto(
            @PathVariable("id") Long id,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);
        log.info("Eliminando foto del usuario ID: {} desde IP: {}", id, ipAddress);

        usuarioService.eliminarFoto(id, ipAddress);

        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<UsuarioResponseDTO> crear(
            RegistroUsuarioRequestDTO registroDTO,
            MultipartFile foto,
            HttpServletRequest request) {

        String ipAddress = IpUtils.getClientIp(request);

        log.info("Creando nuevo usuario: {} desde IP: {}", registroDTO.getUserName(), ipAddress);

        UsuarioResponseDTO response = usuarioService.crearUsuario(registroDTO, foto, ipAddress);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private ResponseEntity<Resource> responderFoto(Usuario usuario) {
        Resource foto = usuarioService.obtenerFoto(usuario);

        MediaType tipo = "png".equals(FileUtils.getFileExtension(foto.getFilename()))
                ? MediaType.IMAGE_PNG
                : MediaType.IMAGE_JPEG;

        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(foto.getFilename()).build().toString())
                .body(foto);
    }
}