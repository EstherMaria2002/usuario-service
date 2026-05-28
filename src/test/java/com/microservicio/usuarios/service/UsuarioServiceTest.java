package com.microservicio.usuarios.service;

import com.microservicio.usuarios.dto.UsuarioRequestDTO;
import com.microservicio.usuarios.dto.UsuarioResponseDTO;
import com.microservicio.usuarios.entity.Usuario;
import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import com.microservicio.usuarios.exception.EmailDuplicadoException;
import com.microservicio.usuarios.exception.UsuarioInactivoException;
import com.microservicio.usuarios.exception.UsuarioNotFoundException;
import com.microservicio.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias del UsuarioService.
 * Se simulan (mock) las dependencias externas (repositorio y procesador async)
 * para probar la lógica de negocio de forma aislada.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UsuarioService - Pruebas Unitarias")
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AsyncUserProcessor asyncUserProcessor;

    @InjectMocks
    private UsuarioService usuarioService;

    // Datos de prueba reutilizables
    private Usuario usuarioActivo;
    private Usuario usuarioInactivo;
    private UsuarioRequestDTO requestDTO;

    @BeforeEach
    void setUp() {
        usuarioActivo = Usuario.builder()
                .id(1L)
                .nombre("Ana García")
                .email("ana@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 1, 15, 10, 0))
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build();

        usuarioInactivo = Usuario.builder()
                .id(2L)
                .nombre("Carlos López")
                .email("carlos@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 2, 20, 9, 0))
                .estado(EstadoUsuario.INACTIVO)
                .eliminado(false)
                .build();

        requestDTO = UsuarioRequestDTO.builder()
                .nombre("Ana García")
                .email("ana@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 1, 15, 10, 0))
                .estado(EstadoUsuario.ACTIVO)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE crearUsuario
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("crearUsuario()")
    class CrearUsuarioTests {

        @Test
        @DisplayName("Debe crear usuario correctamente cuando el email no existe")
        void debeCrearUsuarioExitosamente() {
            // Given
            when(usuarioRepository.existsByEmailAndNoEliminado("ana@example.com")).thenReturn(false);
            when(usuarioRepository.save(any(Usuario.class))).thenReturn(usuarioActivo);

            // When
            UsuarioResponseDTO resultado = usuarioService.crearUsuario(requestDTO);

            // Then
            assertThat(resultado).isNotNull();
            assertThat(resultado.getId()).isEqualTo(1L);
            assertThat(resultado.getNombre()).isEqualTo("Ana García");
            assertThat(resultado.getEmail()).isEqualTo("ana@example.com");
            assertThat(resultado.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);

            verify(usuarioRepository).existsByEmailAndNoEliminado("ana@example.com");
            verify(usuarioRepository).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Debe lanzar EmailDuplicadoException cuando el email ya existe")
        void debeLanzarExcepcionEmailDuplicado() {
            // Given
            when(usuarioRepository.existsByEmailAndNoEliminado("ana@example.com")).thenReturn(true);

            // When / Then
            assertThatThrownBy(() -> usuarioService.crearUsuario(requestDTO))
                    .isInstanceOf(EmailDuplicadoException.class)
                    .hasMessageContaining("ana@example.com");

            verify(usuarioRepository, never()).save(any());
        }

        @Test
        @DisplayName("Debe asignar fecha de registro actual si no se proporciona")
        void debeAsignarFechaRegistroActual() {
            // Given
            UsuarioRequestDTO sinFecha = UsuarioRequestDTO.builder()
                    .nombre("Test")
                    .email("test@example.com")
                    .estado(EstadoUsuario.ACTIVO)
                    // fechaRegistro es null
                    .build();

            when(usuarioRepository.existsByEmailAndNoEliminado(anyString())).thenReturn(false);
            when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
                Usuario u = inv.getArgument(0);
                assertThat(u.getFechaRegistro()).isNotNull(); // debe haberse asignado
                u.setId(99L);
                return u;
            });

            // When
            UsuarioResponseDTO resultado = usuarioService.crearUsuario(sinFecha);

            // Then
            assertThat(resultado).isNotNull();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE obtenerPorId
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("obtenerPorId()")
    class ObtenerPorIdTests {

        @Test
        @DisplayName("Debe retornar el usuario cuando existe")
        void debeRetornarUsuarioExistente() {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(1L)).thenReturn(Optional.of(usuarioActivo));

            // When
            UsuarioResponseDTO resultado = usuarioService.obtenerPorId(1L);

            // Then
            assertThat(resultado.getId()).isEqualTo(1L);
            assertThat(resultado.getNombre()).isEqualTo("Ana García");
            verify(usuarioRepository).findByIdAndNoEliminado(1L);
        }

        @Test
        @DisplayName("Debe lanzar UsuarioNotFoundException cuando no existe")
        void debeLanzarExcepcionCuandoNoExiste() {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(999L)).thenReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> usuarioService.obtenerPorId(999L))
                    .isInstanceOf(UsuarioNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE listarUsuarios
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("listarUsuarios()")
    class ListarUsuariosTests {

        @Test
        @DisplayName("Debe retornar página con usuarios no eliminados")
        void debeRetornarPaginaDeUsuarios() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Page<Usuario> paginaMock = new PageImpl<>(List.of(usuarioActivo, usuarioInactivo));
            when(usuarioRepository.findAllNoEliminados(pageable)).thenReturn(paginaMock);

            // When
            Page<UsuarioResponseDTO> resultado = usuarioService.listarUsuarios(pageable);

            // Then
            assertThat(resultado.getContent()).hasSize(2);
            assertThat(resultado.getContent().get(0).getEmail()).isEqualTo("ana@example.com");
        }

        @Test
        @DisplayName("Debe retornar página vacía cuando no hay usuarios")
        void debeRetornarPaginaVacia() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            when(usuarioRepository.findAllNoEliminados(pageable)).thenReturn(Page.empty());

            // When
            Page<UsuarioResponseDTO> resultado = usuarioService.listarUsuarios(pageable);

            // Then
            assertThat(resultado.getContent()).isEmpty();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE actualizarUsuario
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("actualizarUsuario()")
    class ActualizarUsuarioTests {

        @Test
        @DisplayName("Debe actualizar usuario ACTIVO correctamente")
        void debeActualizarUsuarioActivo() {
            // Given
            UsuarioRequestDTO update = UsuarioRequestDTO.builder()
                    .nombre("Ana García Modificada")
                    .email("ana@example.com")
                    .fechaRegistro(LocalDateTime.now())
                    .estado(EstadoUsuario.ACTIVO)
                    .build();

            when(usuarioRepository.findByIdAndNoEliminado(1L)).thenReturn(Optional.of(usuarioActivo));
            when(usuarioRepository.existsByEmailAndIdNot("ana@example.com", 1L)).thenReturn(false);
            when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

            // When
            UsuarioResponseDTO resultado = usuarioService.actualizarUsuario(1L, update);

            // Then
            assertThat(resultado.getNombre()).isEqualTo("Ana García Modificada");
            verify(usuarioRepository).save(any(Usuario.class));
        }

        @Test
        @DisplayName("Debe lanzar UsuarioInactivoException al intentar cambiar datos de usuario INACTIVO")
        void debeLanzarExcepcionActualizarUsuarioInactivo() {
            // Given - usuario inactivo con datos distintos en el request
            UsuarioRequestDTO update = UsuarioRequestDTO.builder()
                    .nombre("Nuevo nombre")   // dato diferente
                    .email("carlos@example.com")
                    .fechaRegistro(LocalDateTime.now())
                    .estado(EstadoUsuario.INACTIVO)
                    .build();

            when(usuarioRepository.findByIdAndNoEliminado(2L)).thenReturn(Optional.of(usuarioInactivo));

            // When / Then
            assertThatThrownBy(() -> usuarioService.actualizarUsuario(2L, update))
                    .isInstanceOf(UsuarioInactivoException.class)
                    .hasMessageContaining("2");
        }

        @Test
        @DisplayName("Debe permitir reactivar usuario INACTIVO sin cambiar otros datos")
        void debePermitirReactivarUsuarioInactivo() {
            // Given - solo cambia el estado de INACTIVO a ACTIVO, sin tocar nombre ni email
            UsuarioRequestDTO reactivar = UsuarioRequestDTO.builder()
                    .nombre("Carlos López")           // mismo nombre
                    .email("carlos@example.com")      // mismo email
                    .fechaRegistro(LocalDateTime.of(2024, 2, 20, 9, 0))
                    .estado(EstadoUsuario.ACTIVO)      // estado cambia
                    .build();

            when(usuarioRepository.findByIdAndNoEliminado(2L)).thenReturn(Optional.of(usuarioInactivo));
            when(usuarioRepository.existsByEmailAndIdNot("carlos@example.com", 2L)).thenReturn(false);
            when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
                Usuario u = inv.getArgument(0);
                u.setEstado(EstadoUsuario.ACTIVO);
                return u;
            });

            // When
            UsuarioResponseDTO resultado = usuarioService.actualizarUsuario(2L, reactivar);

            // Then
            assertThat(resultado.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        }

        @Test
        @DisplayName("Debe lanzar EmailDuplicadoException si el nuevo email ya está en uso")
        void debeLanzarExcepcionEmailDuplicadoEnActualizacion() {
            // Given
            UsuarioRequestDTO update = UsuarioRequestDTO.builder()
                    .nombre("Ana García")
                    .email("otro@example.com")     // email de otro usuario
                    .fechaRegistro(LocalDateTime.now())
                    .estado(EstadoUsuario.ACTIVO)
                    .build();

            when(usuarioRepository.findByIdAndNoEliminado(1L)).thenReturn(Optional.of(usuarioActivo));
            when(usuarioRepository.existsByEmailAndIdNot("otro@example.com", 1L)).thenReturn(true);

            // When / Then
            assertThatThrownBy(() -> usuarioService.actualizarUsuario(1L, update))
                    .isInstanceOf(EmailDuplicadoException.class);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE eliminarUsuario
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("eliminarUsuario()")
    class EliminarUsuarioTests {

        @Test
        @DisplayName("Debe marcar el usuario como eliminado (soft delete)")
        void debeEliminarUsuarioLogicamente() {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(1L)).thenReturn(Optional.of(usuarioActivo));
            when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

            // When
            usuarioService.eliminarUsuario(1L);

            // Then: verificar que se llamó save con eliminado=true
            verify(usuarioRepository).save(argThat(u -> u.isEliminado() == true));
        }

        @Test
        @DisplayName("Debe lanzar UsuarioNotFoundException si el usuario no existe")
        void debeLanzarExcepcionCuandoUsuarioNoExiste() {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(500L)).thenReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> usuarioService.eliminarUsuario(500L))
                    .isInstanceOf(UsuarioNotFoundException.class);

            verify(usuarioRepository, never()).save(any());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS DE procesarUsuarioAsync
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("procesarUsuarioAsync()")
    class ProcesarAsyncTests {

        @Test
        @DisplayName("Debe disparar procesamiento asíncrono y retornar CompletableFuture")
        void debeDispararProcesamientoAsync() throws Exception {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(1L)).thenReturn(Optional.of(usuarioActivo));
            when(asyncUserProcessor.procesarUsuarioCompleto(1L, "ana@example.com", "Ana García"))
                    .thenReturn(CompletableFuture.completedFuture("Procesado exitosamente"));

            // When
            CompletableFuture<String> futuro = usuarioService.procesarUsuarioAsync(1L);

            // Then
            assertThat(futuro).isNotNull();
            String resultado = futuro.get();
            assertThat(resultado).isEqualTo("Procesado exitosamente");

            verify(asyncUserProcessor).procesarUsuarioCompleto(1L, "ana@example.com", "Ana García");
        }

        @Test
        @DisplayName("Debe lanzar UsuarioNotFoundException si el usuario no existe al procesar async")
        void debeLanzarExcepcionCuandoUsuarioNoExisteEnAsync() {
            // Given
            when(usuarioRepository.findByIdAndNoEliminado(999L)).thenReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> usuarioService.procesarUsuarioAsync(999L))
                    .isInstanceOf(UsuarioNotFoundException.class);
        }
    }
}
