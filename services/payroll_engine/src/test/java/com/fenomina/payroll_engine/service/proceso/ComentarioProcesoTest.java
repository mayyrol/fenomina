package com.fenomina.payroll_engine.service.proceso;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.controller.ProcesoLiquidacionController;
import com.fenomina.payroll_engine.dto.request.ComentarioProcesoRequestDTO;
import com.fenomina.payroll_engine.dto.response.ProcesoLiquidacionResponseDTO;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.EstadoProceso;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.exception.ComentarioNoPermitidoException;
import com.fenomina.payroll_engine.exception.ProcesoLiquidacionNotFoundException;
import com.fenomina.payroll_engine.mapper.ProcesoLiquidacionMapper;
import com.fenomina.payroll_engine.repository.CabeceraLiquiPrestacionRepository;
import com.fenomina.payroll_engine.repository.DetalleLiquiPrestacionRepository;
import com.fenomina.payroll_engine.repository.NominaCabeceraRepository;
import com.fenomina.payroll_engine.repository.NovedadRepository;
import com.fenomina.payroll_engine.repository.ProcesoLiquidacionRepository;
import com.fenomina.payroll_engine.security.CustomUserDetails;
import com.fenomina.payroll_engine.validator.NovedadValidator;
import com.fenomina.payroll_engine.validator.ProcesoLiquidacionValidator;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComentarioProcesoTest {

    private static final Long PROCESO_ID = 10L;
    private static final Long AUDITOR_ID = 100L;
    private static final Long RRHH_ID = 200L;

    @Mock private ProcesoLiquidacionRepository procesoRepository;
    @Mock private NovedadRepository novedadRepository;
    @Mock private NominaCabeceraRepository nominaCabeceraRepository;
    @Mock private EstadoProcesoValidator estadoValidator;
    @Mock private MasterDataClientWrapper masterDataClient;
    @Mock private ProcesoLiquidacionValidator procesoValidator;
    @Mock private NovedadValidator novedadValidator;
    @Mock private CabeceraLiquiPrestacionRepository cabeceraLiquiPrestacionRepository;
    @Mock private DetalleLiquiPrestacionRepository detalleLiquiPrestacionRepository;

    @InjectMocks
    private ProcesoLiquidacionServiceImpl service;

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @AfterEach
    void limpiarContextoDeSeguridad() {
        SecurityContextHolder.clearContext();
    }

    private ProcesoLiquidacion proceso(EstadoProceso estado, TipoProceso tipo) {
        ProcesoLiquidacion p = new ProcesoLiquidacion();
        p.setProcesoLiquiId(PROCESO_ID);
        p.setFkIdEmpresa(1L);
        p.setFkUsuarioId(1L);
        p.setTipoProceso(tipo);
        p.setEstadoProcNomina(estado);
        p.setAnio(2026);
        p.setPeriodo(1);
        return p;
    }

    private ProcesoLiquidacion procesoConComentario(EstadoProceso estado) {
        ProcesoLiquidacion p = proceso(estado, TipoProceso.NOMINA_MENSUAL);
        p.setComentarioAuditoria("Revisar valor de horas extra");
        p.setComentarioPor(AUDITOR_ID);
        p.setComentarioAt(LocalDateTime.now().minusDays(1));
        return p;
    }

    private void procesoExiste(ProcesoLiquidacion p) {
        when(procesoRepository.findById(PROCESO_ID)).thenReturn(Optional.of(p));
    }

    private void guardarDevuelveElMismo() {
        when(procesoRepository.save(any(ProcesoLiquidacion.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private void autenticarComo(String rol) {
        CustomUserDetails user = new CustomUserDetails(1L, "usuario", rol, null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private ProcesoLiquidacionMapper nuevoMapper() {
        return new ProcesoLiquidacionMapper(
                Mockito.mock(NominaCabeceraRepository.class),
                Mockito.mock(CabeceraLiquiPrestacionRepository.class),
                Mockito.mock(DetalleLiquiPrestacionRepository.class),
                Mockito.mock(ProcesoLiquidacionRepository.class));
    }

    private ProcesoLiquidacion procesoRevisado() {
        ProcesoLiquidacion p = procesoConComentario(EstadoProceso.PENDIENTE_PAGO);
        p.setComentarioCheckPor(RRHH_ID);
        p.setComentarioCheckAt(LocalDateTime.now());
        return p;
    }

    @ParameterizedTest(name = "comentar en {0} funciona")
    @EnumSource(value = EstadoProceso.class, names = {"PENDIENTE_PAGO", "PAGADO"})
    @DisplayName("Comentar en PENDIENTE_PAGO y PAGADO guarda texto, autor y fecha")
    void comentar_enEstadosPermitidos_guardaComentario(EstadoProceso estado) {
        procesoExiste(proceso(estado, TipoProceso.NOMINA_MENSUAL));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.comentar(PROCESO_ID, "  Falta soporte  ", AUDITOR_ID);

        assertEquals("Falta soporte", r.getComentarioAuditoria());
        assertEquals(AUDITOR_ID, r.getComentarioPor());
        assertNotNull(r.getComentarioAt());
        assertNull(r.getComentarioCheckPor());
        assertNull(r.getComentarioCheckAt());
    }

    @ParameterizedTest(name = "comentar en {0} devuelve conflicto")
    @EnumSource(value = EstadoProceso.class, names = {"BORRADOR", "ANULADO"})
    @DisplayName("Comentar en BORRADOR y ANULADO lanza ComentarioNoPermitidoException")
    void comentar_enEstadosNoPermitidos_lanzaExcepcion(EstadoProceso estado) {
        procesoExiste(proceso(estado, TipoProceso.NOMINA_MENSUAL));

        assertThrows(ComentarioNoPermitidoException.class,
                () -> service.comentar(PROCESO_ID, "texto", AUDITOR_ID));

        verify(procesoRepository, never()).save(any());
    }

    @ParameterizedTest(name = "comentar {0} en CERRADO funciona")
    @EnumSource(value = TipoProceso.class, names = {"NOMINA_MENSUAL", "NOMINA_QUINCENAL"})
    @DisplayName("Comentar una nómina en CERRADO guarda el texto")
    void comentar_nominaCerrada_guardaComentario(TipoProceso tipo) {
        procesoExiste(proceso(EstadoProceso.CERRADO, tipo));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.comentar(PROCESO_ID, "ok", AUDITOR_ID);

        assertEquals("ok", r.getComentarioAuditoria());
    }

    @ParameterizedTest(name = "comentar {0} en CERRADO devuelve conflicto")
    @EnumSource(value = TipoProceso.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"NOMINA_MENSUAL", "NOMINA_QUINCENAL"})
    @DisplayName("Comentar una prestación en CERRADO lanza ComentarioNoPermitidoException")
    void comentar_prestacionCerrada_lanzaExcepcion(TipoProceso tipo) {
        procesoExiste(proceso(EstadoProceso.CERRADO, tipo));

        assertThrows(ComentarioNoPermitidoException.class,
                () -> service.comentar(PROCESO_ID, "texto", AUDITOR_ID));

        verify(procesoRepository, never()).save(any());
    }


    @ParameterizedTest(name = "comentar proceso tipo {0}")
    @EnumSource(TipoProceso.class)
    @DisplayName("Comentar funciona para nómina, prima, cesantías e intereses")
    void comentar_aplicaATodosLosTiposDeProceso(TipoProceso tipo) {
        procesoExiste(proceso(EstadoProceso.PENDIENTE_PAGO, tipo));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.comentar(PROCESO_ID, "ok", AUDITOR_ID);

        assertEquals("ok", r.getComentarioAuditoria());
    }

    @Test
    @DisplayName("Reemplazar un comentario ya revisado reinicia el check")
    void comentar_reemplazaYReiniciaCheck() {
        procesoExiste(procesoRevisado());
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.comentar(PROCESO_ID, "Comentario nuevo", AUDITOR_ID);

        assertEquals("Comentario nuevo", r.getComentarioAuditoria());
        assertNull(r.getComentarioCheckPor());
        assertNull(r.getComentarioCheckAt());
    }

    @Test
    @DisplayName("Comentar un proceso inexistente lanza ProcesoLiquidacionNotFoundException")
    void comentar_procesoInexistente_lanzaNotFound() {
        when(procesoRepository.findById(PROCESO_ID)).thenReturn(Optional.empty());

        assertThrows(ProcesoLiquidacionNotFoundException.class,
                () -> service.comentar(PROCESO_ID, "texto", AUDITOR_ID));
    }

    @Test
    @DisplayName("Check conserva el texto y registra quién y cuándo")
    void check_conservaTextoYRegistraRevision() {
        procesoExiste(procesoConComentario(EstadoProceso.PENDIENTE_PAGO));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.marcarComentarioRevisado(PROCESO_ID, RRHH_ID);

        assertEquals("Revisar valor de horas extra", r.getComentarioAuditoria());
        assertEquals(RRHH_ID, r.getComentarioCheckPor());
        assertNotNull(r.getComentarioCheckAt());
    }

    @Test
    @DisplayName("Check funciona aunque el proceso ya esté ANULADO")
    void check_funcionaEnCualquierEstado() {
        procesoExiste(procesoConComentario(EstadoProceso.ANULADO));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.marcarComentarioRevisado(PROCESO_ID, RRHH_ID);

        assertNotNull(r.getComentarioCheckAt());
    }

    @Test
    @DisplayName("Check sobre un comentario ya revisado no cambia nada (idempotente)")
    void check_yaRevisado_noGuarda() {
        ProcesoLiquidacion p = procesoRevisado();
        LocalDateTime checkOriginal = p.getComentarioCheckAt();
        procesoExiste(p);

        ProcesoLiquidacion r = service.marcarComentarioRevisado(PROCESO_ID, 999L);

        assertEquals(RRHH_ID, r.getComentarioCheckPor());
        assertEquals(checkOriginal, r.getComentarioCheckAt());
        verify(procesoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Check sobre un proceso sin comentario no hace nada (idempotente)")
    void check_sinComentario_noGuarda() {
        procesoExiste(proceso(EstadoProceso.PENDIENTE_PAGO, TipoProceso.NOMINA_MENSUAL));

        ProcesoLiquidacion r = service.marcarComentarioRevisado(PROCESO_ID, RRHH_ID);

        assertNull(r.getComentarioCheckAt());
        verify(procesoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Borrar deja las cinco columnas del comentario en null")
    void borrar_limpiaTodasLasColumnas() {
        procesoExiste(procesoRevisado());
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.borrarComentario(PROCESO_ID, AUDITOR_ID);

        assertNull(r.getComentarioAuditoria());
        assertNull(r.getComentarioPor());
        assertNull(r.getComentarioAt());
        assertNull(r.getComentarioCheckPor());
        assertNull(r.getComentarioCheckAt());
    }

    @Test
    @DisplayName("Borrar dos veces es idempotente: el segundo borrado no guarda")
    void borrar_sinComentario_noGuarda() {
        procesoExiste(proceso(EstadoProceso.PAGADO, TipoProceso.PRIMA_SEMESTRAL));

        ProcesoLiquidacion r = service.borrarComentario(PROCESO_ID, AUDITOR_ID);

        assertNull(r.getComentarioAuditoria());
        verify(procesoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Borrar funciona aunque el proceso ya esté ANULADO")
    void borrar_funcionaEnCualquierEstado() {
        procesoExiste(procesoConComentario(EstadoProceso.ANULADO));
        guardarDevuelveElMismo();

        ProcesoLiquidacion r = service.borrarComentario(PROCESO_ID, AUDITOR_ID);

        assertNull(r.getComentarioAuditoria());
    }

    @ParameterizedTest(name = "[{index}] comentario invalido")
    @ValueSource(strings = {"", "   "})
    @DisplayName("Comentario vacío o en blanco no pasa la validación")
    void dto_vacioOEnBlanco_esInvalido(String texto) {
        assertFalse(validator.validate(new ComentarioProcesoRequestDTO(texto)).isEmpty());
    }

    @Test
    @DisplayName("Comentario null no pasa la validación")
    void dto_null_esInvalido() {
        assertFalse(validator.validate(new ComentarioProcesoRequestDTO(null)).isEmpty());
    }

    @Test
    @DisplayName("Comentario de 501 caracteres no pasa y de 500 sí pasa")
    void dto_limiteDe500Caracteres() {
        assertFalse(validator.validate(
                new ComentarioProcesoRequestDTO("a".repeat(501))).isEmpty());
        assertTrue(validator.validate(
                new ComentarioProcesoRequestDTO("a".repeat(500))).isEmpty());
    }

    private String rolesDe(String metodo, Class<?>... params) throws NoSuchMethodException {
        Method m = ProcesoLiquidacionController.class.getMethod(metodo, params);
        PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
        assertNotNull(pa, "El método " + metodo + " debe tener @PreAuthorize");
        return pa.value();
    }

    @Test
    @DisplayName("Comentar: solo SUPER_ADMIN y AUDITOR")
    void roles_comentar() throws NoSuchMethodException {
        String roles = rolesDe("comentar", Long.class, ComentarioProcesoRequestDTO.class);

        assertTrue(roles.contains("'SUPER_ADMIN'"));
        assertTrue(roles.contains("'AUDITOR'"));
        assertFalse(roles.contains("'RRHH'"));
        assertFalse(roles.contains("'CLIENTE_EMPRESA'"));
    }

    @Test
    @DisplayName("Borrar: solo SUPER_ADMIN y AUDITOR")
    void roles_borrar() throws NoSuchMethodException {
        String roles = rolesDe("borrarComentario", Long.class);

        assertTrue(roles.contains("'SUPER_ADMIN'"));
        assertTrue(roles.contains("'AUDITOR'"));
        assertFalse(roles.contains("'RRHH'"));
        assertFalse(roles.contains("'CLIENTE_EMPRESA'"));
    }

    @Test
    @DisplayName("Check: solo SUPER_ADMIN y RRHH")
    void roles_check() throws NoSuchMethodException {
        String roles = rolesDe("marcarComentarioRevisado", Long.class);

        assertTrue(roles.contains("'SUPER_ADMIN'"));
        assertTrue(roles.contains("'RRHH'"));
        assertFalse(roles.contains("'AUDITOR'"));
        assertFalse(roles.contains("'CLIENTE_EMPRESA'"));
    }

    @ParameterizedTest(name = "{0} ve el comentario")
    @ValueSource(strings = {"SUPER_ADMIN", "RRHH", "AUDITOR"})
    @DisplayName("SUPER_ADMIN, RRHH y AUDITOR reciben el comentario en toResponse")
    void mapper_rolesAutorizados_veComentario(String rol) {
        autenticarComo(rol);

        ProcesoLiquidacionResponseDTO dto =
                nuevoMapper().toResponse(procesoRevisado());

        assertEquals("Revisar valor de horas extra", dto.comentarioAuditoria());
        assertEquals(AUDITOR_ID, dto.comentarioPor());
        assertNotNull(dto.comentarioAt());
        assertEquals(RRHH_ID, dto.comentarioCheckPor());
        assertNotNull(dto.comentarioCheckAt());
    }

    @Test
    @DisplayName("CLIENTE_EMPRESA recibe los campos del comentario en null")
    void mapper_clienteEmpresa_noVeComentario() {
        autenticarComo("CLIENTE_EMPRESA");

        ProcesoLiquidacionResponseDTO dto =
                nuevoMapper().toResponse(procesoRevisado());

        assertNull(dto.comentarioAuditoria());
        assertNull(dto.comentarioPor());
        assertNull(dto.comentarioAt());
        assertNull(dto.comentarioCheckPor());
        assertNull(dto.comentarioCheckAt());
    }

    @Test
    @DisplayName("Sin usuario autenticado el comentario no se expone")
    void mapper_sinUsuario_noVeComentario() {
        ProcesoLiquidacionResponseDTO dto =
                nuevoMapper().toResponse(procesoRevisado());

        assertNull(dto.comentarioAuditoria());
    }

    @Test
    @DisplayName("toResponseList aplica la misma regla de visibilidad")
    void mapper_lista_respetaVisibilidad() {
        ProcesoLiquidacion p = procesoRevisado();

        autenticarComo("RRHH");
        List<ProcesoLiquidacionResponseDTO> paraRrhh =
                nuevoMapper().toResponseList(List.of(p));
        assertEquals("Revisar valor de horas extra", paraRrhh.get(0).comentarioAuditoria());

        autenticarComo("CLIENTE_EMPRESA");
        List<ProcesoLiquidacionResponseDTO> paraCliente =
                nuevoMapper().toResponseList(List.of(p));
        assertNull(paraCliente.get(0).comentarioAuditoria());
        assertNull(paraCliente.get(0).comentarioCheckAt());
    }
}