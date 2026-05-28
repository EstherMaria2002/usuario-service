package com.microservicio.usuarios.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.microservicio.usuarios.dto.UsuarioRequestDTO;
import com.microservicio.usuarios.dto.UsuarioResponseDTO;
import com.microservicio.usuarios.entity.Usuario;
import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import com.microservicio.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Pruebas de integración end-to-end usando Testcontainers con PostgreSQL real.
 *
 * @SpringBootTest levanta el contexto completo de la aplicación.
 * @Testcontainers gestiona automáticamente el ciclo de vida del contenedor Docker.
 *
 * Nota: requiere Docker en ejecución para correr estas pruebas.
 * Si no tienes Docker, usa el perfil H2 en su lugar: @ActiveProfiles("test")
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("UsuarioController - Integración con Testcontainers (PostgreSQL)")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class UsuarioControllerIntegrationTest {

    /**
     * Contenedor PostgreSQL gestionado por Testcontainers.
     * Se levanta una vez para toda la clase de prueba.
     */
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("test_usuarios_db")
            .withUsername("test_user")
            .withPassword("test_pass");

    /**
     * Sobreescribe las propiedades de conexión a BD con los valores del contenedor.
     */
    @DynamicPropertySource
    static void configurarPropiedades(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private ObjectMapper objectMapper;

    // ID de usuario creado en tests para reutilizar entre tests ordenados
    private static Long usuarioIdCreado;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @AfterEach
    void limpiar() {
        // Limpia entre tests para evitar colisiones de datos
        usuarioRepository.deleteAll();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TESTS COMPLETOS END-TO-END
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("POST /api/usuarios - integración: debe crear usuario en PostgreSQL")
    void integration_crearUsuario() throws Exception {
        UsuarioRequestDTO request = UsuarioRequestDTO.builder()
                .nombre("María Pérez")
                .email("maria@example.com")
                .fechaRegistro(LocalDateTime.of(2024, 3, 1, 12, 0))
                .estado(EstadoUsuario.ACTIVO)
                .build();

        MvcResult resultado = mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andReturn();

        // Verificar persistencia real en PostgreSQL
        String responseJson = resultado.getResponse().getContentAsString();
        UsuarioResponseDTO response = objectMapper.readValue(responseJson, UsuarioResponseDTO.class);
        usuarioIdCreado = response.getId();

        assertThat(usuarioRepository.findByIdAndNoEliminado(usuarioIdCreado)).isPresent();
    }

    @Test
    @Order(2)
    @DisplayName("POST /api/usuarios - integración: debe rechazar email duplicado con 409")
    void integration_emailDuplicado() throws Exception {
        // Crear primer usuario
        Usuario existente = Usuario.builder()
                .nombre("Juan Torres")
                .email("juan@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build();
        usuarioRepository.save(existente);

        // Intentar crear con el mismo email
        UsuarioRequestDTO duplicado = UsuarioRequestDTO.builder()
                .nombre("Otro Juan")
                .email("juan@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicado)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test
    @Order(3)
    @DisplayName("GET /api/usuarios/{id} - integración: debe obtener usuario por ID")
    void integration_obtenerPorId() throws Exception {
        // Crear usuario en BD
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre("Laura Sánchez")
                .email("laura@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build());

        mockMvc.perform(get("/api/usuarios/" + usuario.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.getId()))
                .andExpect(jsonPath("$.nombre").value("Laura Sánchez"));
    }

    @Test
    @Order(4)
    @DisplayName("GET /api/usuarios - integración: debe listar usuarios con paginación")
    void integration_listarUsuarios() throws Exception {
        // Crear 3 usuarios
        for (int i = 1; i <= 3; i++) {
            usuarioRepository.save(Usuario.builder()
                    .nombre("Usuario " + i)
                    .email("user" + i + "@example.com")
                    .fechaRegistro(LocalDateTime.now())
                    .estado(EstadoUsuario.ACTIVO)
                    .eliminado(false)
                    .build());
        }

        mockMvc.perform(get("/api/usuarios")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0]").exists());
    }

    @Test
    @Order(5)
    @DisplayName("PUT /api/usuarios/{id} - integración: debe actualizar usuario ACTIVO")
    void integration_actualizarUsuario() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre("Pedro Ruiz")
                .email("pedro@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build());

        UsuarioRequestDTO actualizar = UsuarioRequestDTO.builder()
                .nombre("Pedro Ruiz Modificado")
                .email("pedro@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        mockMvc.perform(put("/api/usuarios/" + usuario.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actualizar)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Pedro Ruiz Modificado"));

        // Verificar en BD
        assertThat(usuarioRepository.findByIdAndNoEliminado(usuario.getId())
                .map(Usuario::getNombre).orElse(""))
                .isEqualTo("Pedro Ruiz Modificado");
    }

    @Test
    @Order(6)
    @DisplayName("DELETE /api/usuarios/{id} - integración: debe hacer soft delete")
    void integration_eliminarUsuario() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre("Sofía Martín")
                .email("sofia@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build());

        mockMvc.perform(delete("/api/usuarios/" + usuario.getId()))
                .andExpect(status().isNoContent());

        // El registro sigue en BD pero con eliminado=true
        assertThat(usuarioRepository.findById(usuario.getId()))
                .isPresent()
                .get()
                .extracting(Usuario::isEliminado)
                .isEqualTo(true);

        // Ya no aparece en consultas normales
        assertThat(usuarioRepository.findByIdAndNoEliminado(usuario.getId()))
                .isEmpty();
    }

    @Test
    @Order(7)
    @DisplayName("POST /api/usuarios/{id}/procesar-async - integración: debe retornar 202 inmediatamente")
    void integration_procesarAsync_debeRetornar202Inmediatamente() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre("Roberto Díaz")
                .email("roberto@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(false)
                .build());

        long tiempoInicio = System.currentTimeMillis();

        mockMvc.perform(post("/api/usuarios/" + usuario.getId() + "/procesar-async"))
                .andDo(print())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.estado").value("PROCESANDO"))
                .andExpect(jsonPath("$.usuarioId").value(usuario.getId()));

        long tiempoRespuesta = System.currentTimeMillis() - tiempoInicio;

        // La respuesta debe llegar MUCHO antes que los 2 segundos de Thread.sleep en la tarea async
        // Damos un margen de 1500ms para tolerancia en CI/CD
        assertThat(tiempoRespuesta)
                .as("La respuesta 202 debe llegar antes de 1500ms (la tarea async tarda 2000ms+)")
                .isLessThan(1500L);
    }

    @Test
    @Order(8)
    @DisplayName("GET /api/usuarios/{id} - integración: debe retornar 404 si usuario fue eliminado")
    void integration_noDeveRetornarUsuarioEliminado() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre("Elena Moreno")
                .email("elena@example.com")
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .eliminado(true)  // ya eliminado
                .build());

        mockMvc.perform(get("/api/usuarios/" + usuario.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(9)
    @DisplayName("POST /api/usuarios - integración: debe rechazar campos inválidos")
    void integration_validacionCamposInvalidos() throws Exception {
        UsuarioRequestDTO invalido = UsuarioRequestDTO.builder()
                .nombre("A")                    // muy corto (min 2)
                .email("correo-sin-arroba")      // email inválido
                .fechaRegistro(LocalDateTime.now())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores").exists())
                .andExpect(jsonPath("$.errores.email").exists());
    }
}
