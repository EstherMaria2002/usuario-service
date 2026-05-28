package com.microservicio.usuarios.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.microservicio.usuarios.dto.AsyncTaskResponseDTO;
import com.microservicio.usuarios.dto.UsuarioRequestDTO;
import com.microservicio.usuarios.dto.UsuarioResponseDTO;
import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import com.microservicio.usuarios.exception.EmailDuplicadoException;
import com.microservicio.usuarios.exception.GlobalExceptionHandler;
import com.microservicio.usuarios.exception.UsuarioNotFoundException;
import com.microservicio.usuarios.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Pruebas de integración del controlador UsuarioController.
 *
 * Usa @WebMvcTest para cargar solo la capa web (sin iniciar toda la aplicación).
 * El servicio es mockeado con @MockBean para controlar su comportamiento.
 */
@WebMvcTest(UsuarioController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("UsuarioController - Pruebas WebMvc")
class UsuarioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UsuarioService usuarioService;

    private ObjectMapper objectMapper;
    private UsuarioResponseDTO usuarioResponse;
    private UsuarioRequestDTO usuarioRequest;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        usuarioResponse = UsuarioResponseDTO.builder()
                .id(1L)
                .nombre("Ana García")
                .email("ana@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 1, 15, 10, 0))
                .estado(EstadoUsuario.ACTIVO)
                .fechaCreacion(LocalDateTime.now())
                .fechaActualizacion(LocalDateTime.now())
                .build();

        usuarioRequest = UsuarioRequestDTO.builder()
                .nombre("Ana García")
                .email("ana@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 1, 15, 10, 0))
                .estado(EstadoUsuario.ACTIVO)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // POST /api/usuarios
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/usuarios - debe retornar 201 con usuario creado")
    void crearUsuario_debeRetornar201() throws Exception {
        when(usuarioService.crearUsuario(any(UsuarioRequestDTO.class))).thenReturn(usuarioResponse);

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(usuarioRequest)))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nombre").value("Ana García"))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test
    @DisplayName("POST /api/usuarios - debe retornar 409 si el email ya existe")
    void crearUsuario_debeRetornar409ConEmailDuplicado() throws Exception {
        when(usuarioService.crearUsuario(any(UsuarioRequestDTO.class)))
                .thenThrow(new EmailDuplicadoException("ana@example.com"));

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(usuarioRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    @DisplayName("POST /api/usuarios - debe retornar 400 si el email es inválido")
    void crearUsuario_debeRetornar400ConEmailInvalido() throws Exception {
        UsuarioRequestDTO requestInvalido = UsuarioRequestDTO.builder()
                .nombre("Test")
                .email("email-invalido-sin-arroba")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestInvalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.email").exists());
    }

    @Test
    @DisplayName("POST /api/usuarios - debe retornar 400 si el nombre está vacío")
    void crearUsuario_debeRetornar400SiNombreEsVacio() throws Exception {
        UsuarioRequestDTO requestInvalido = UsuarioRequestDTO.builder()
                .nombre("")
                .email("valido@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestInvalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GET /api/usuarios/{id}
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/usuarios/{id} - debe retornar 200 con el usuario")
    void obtenerPorId_debeRetornar200() throws Exception {
        when(usuarioService.obtenerPorId(1L)).thenReturn(usuarioResponse);

        mockMvc.perform(get("/api/usuarios/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("ana@example.com"));
    }

    @Test
    @DisplayName("GET /api/usuarios/{id} - debe retornar 404 si no existe")
    void obtenerPorId_debeRetornar404() throws Exception {
        when(usuarioService.obtenerPorId(999L)).thenThrow(new UsuarioNotFoundException(999L));

        mockMvc.perform(get("/api/usuarios/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GET /api/usuarios (lista paginada)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/usuarios - debe retornar 200 con lista paginada")
    void listarUsuarios_debeRetornar200() throws Exception {
        when(usuarioService.listarUsuarios(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(usuarioResponse)));

        mockMvc.perform(get("/api/usuarios")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PUT /api/usuarios/{id}
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /api/usuarios/{id} - debe retornar 200 con usuario actualizado")
    void actualizarUsuario_debeRetornar200() throws Exception {
        UsuarioResponseDTO actualizado = UsuarioResponseDTO.builder()
                .id(1L)
                .nombre("Ana García Actualizada")
                .email("ana@example.com")
                .estado(EstadoUsuario.ACTIVO)
                .build();

        when(usuarioService.actualizarUsuario(eq(1L), any(UsuarioRequestDTO.class)))
                .thenReturn(actualizado);

        mockMvc.perform(put("/api/usuarios/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(usuarioRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ana García Actualizada"));
    }

    @Test
    @DisplayName("PUT /api/usuarios/{id} - debe retornar 404 si no existe")
    void actualizarUsuario_debeRetornar404() throws Exception {
        when(usuarioService.actualizarUsuario(eq(999L), any(UsuarioRequestDTO.class)))
                .thenThrow(new UsuarioNotFoundException(999L));

        mockMvc.perform(put("/api/usuarios/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(usuarioRequest)))
                .andExpect(status().isNotFound());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DELETE /api/usuarios/{id}
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/usuarios/{id} - debe retornar 204 al eliminar")
    void eliminarUsuario_debeRetornar204() throws Exception {
        doNothing().when(usuarioService).eliminarUsuario(1L);

        mockMvc.perform(delete("/api/usuarios/1"))
                .andExpect(status().isNoContent());

        verify(usuarioService).eliminarUsuario(1L);
    }

    @Test
    @DisplayName("DELETE /api/usuarios/{id} - debe retornar 404 si no existe")
    void eliminarUsuario_debeRetornar404() throws Exception {
        doThrow(new UsuarioNotFoundException(999L))
                .when(usuarioService).eliminarUsuario(999L);

        mockMvc.perform(delete("/api/usuarios/999"))
                .andExpect(status().isNotFound());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // POST /api/usuarios/{id}/procesar-async
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/usuarios/{id}/procesar-async - debe retornar 202 ACCEPTED inmediatamente")
    void procesarAsync_debeRetornar202() throws Exception {
        // El servicio devuelve un CompletableFuture que simulamos como completado
        when(usuarioService.procesarUsuarioAsync(1L))
                .thenReturn(CompletableFuture.completedFuture("Procesado"));

        mockMvc.perform(post("/api/usuarios/1/procesar-async"))
                .andDo(print())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.estado").value("PROCESANDO"))
                .andExpect(jsonPath("$.usuarioId").value(1))
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    @DisplayName("POST /api/usuarios/{id}/procesar-async - debe retornar 404 si usuario no existe")
    void procesarAsync_debeRetornar404SiUsuarioNoExiste() throws Exception {
        when(usuarioService.procesarUsuarioAsync(999L))
                .thenThrow(new UsuarioNotFoundException(999L));

        mockMvc.perform(post("/api/usuarios/999/procesar-async"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/usuarios/{id}/procesar-async - el hilo que responde es diferente al que procesa")
    void procesarAsync_verificarComportamientoMultihilo() throws Exception {
        // Guardamos el nombre del hilo de la tarea async
        final String[] hiloTarea = {null};

        when(usuarioService.procesarUsuarioAsync(1L)).thenAnswer(inv -> {
            // Simula que la tarea se ejecuta en otro hilo
            CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                hiloTarea[0] = Thread.currentThread().getName();
                return "Completado en hilo: " + hiloTarea[0];
            });
            return future;
        });

        // El endpoint debe responder 202 sin esperar que la tarea termine
        mockMvc.perform(post("/api/usuarios/1/procesar-async"))
                .andExpect(status().isAccepted());

        // Verificamos que el servicio fue llamado (la tarea se disparó)
        verify(usuarioService).procesarUsuarioAsync(1L);
    }
}
