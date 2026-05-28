package com.microservicio.usuarios.service;

import com.microservicio.usuarios.dto.UsuarioRequestDTO;
import com.microservicio.usuarios.dto.UsuarioResponseDTO;
import com.microservicio.usuarios.entity.Usuario;
import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import com.microservicio.usuarios.exception.EmailDuplicadoException;
import com.microservicio.usuarios.exception.UsuarioInactivoException;
import com.microservicio.usuarios.exception.UsuarioNotFoundException;
import com.microservicio.usuarios.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

/**
 * Servicio principal de negocio para gestión de usuarios.
 *
 * Contiene tanto operaciones síncronas (CRUD) como la operación asíncrona
 * que dispara el procesamiento en segundo plano usando AsyncUserProcessor.
 *
 * Las reglas de negocio implementadas son:
 *   - Email único y válido
 *   - No se puede actualizar un usuario INACTIVO (salvo cambio de estado)
 *   - Soft delete: no se elimina físicamente del DB
 */
@Service
@Transactional(readOnly = true)
public class UsuarioService {

    private static final Logger log = LoggerFactory.getLogger(UsuarioService.class);

    private final UsuarioRepository usuarioRepository;
    private final AsyncUserProcessor asyncUserProcessor;

    public UsuarioService(UsuarioRepository usuarioRepository, AsyncUserProcessor asyncUserProcessor) {
        this.usuarioRepository = usuarioRepository;
        this.asyncUserProcessor = asyncUserProcessor;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CRUD SÍNCRONO
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Crea un nuevo usuario tras validar unicidad de email.
     *
     * @param requestDTO datos del nuevo usuario
     * @return DTO con el usuario creado (incluye ID asignado)
     * @throws EmailDuplicadoException si ya existe un usuario activo con ese email
     */
    @Transactional
    public UsuarioResponseDTO crearUsuario(UsuarioRequestDTO requestDTO) {
        log.info("[{}] Creando usuario con email: {}", Thread.currentThread().getName(), requestDTO.getEmail());

        // Validar unicidad del email
        if (usuarioRepository.existsByEmailAndNoEliminado(requestDTO.getEmail())) {
            log.warn("Intento de crear usuario con email duplicado: {}", requestDTO.getEmail());
            throw new EmailDuplicadoException(requestDTO.getEmail());
        }

        Usuario usuario = Usuario.builder()
                .nombre(requestDTO.getNombre())
                .email(requestDTO.getEmail())
                .fechaRegistro(requestDTO.getFechaRegistro() != null
                        ? requestDTO.getFechaRegistro()
                        : LocalDateTime.now())
                .estado(requestDTO.getEstado())
                .eliminado(false)
                .build();

        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario creado exitosamente con ID: {}", guardado.getId());
        return UsuarioResponseDTO.fromEntity(guardado);
    }

    /**
     * Obtiene un usuario por ID. Solo devuelve usuarios no eliminados.
     *
     * @param id identificador del usuario
     * @return DTO del usuario encontrado
     * @throws UsuarioNotFoundException si no existe o fue eliminado
     */
    public UsuarioResponseDTO obtenerPorId(Long id) {
        log.debug("Buscando usuario con ID: {}", id);
        Usuario usuario = buscarUsuarioActivoOLanzarExcepcion(id);
        return UsuarioResponseDTO.fromEntity(usuario);
    }

    /**
     * Lista todos los usuarios no eliminados, con paginación.
     *
     * @param pageable configuración de página y tamaño
     * @return página de DTOs de usuario
     */
    public Page<UsuarioResponseDTO> listarUsuarios(Pageable pageable) {
        log.debug("Listando usuarios - página: {}, tamaño: {}",
                pageable.getPageNumber(), pageable.getPageSize());
        return usuarioRepository.findAllNoEliminados(pageable)
                .map(UsuarioResponseDTO::fromEntity);
    }

    /**
     * Actualiza un usuario existente.
     *
     * Reglas de negocio:
     *   - El usuario debe existir y no estar eliminado.
     *   - Si el usuario es INACTIVO, solo se permite cambiar el estado a ACTIVO.
     *   - No se permite actualizar otro campo si el usuario está INACTIVO.
     *
     * @param id         ID del usuario a actualizar
     * @param requestDTO nuevos datos del usuario
     * @return DTO del usuario actualizado
     * @throws UsuarioNotFoundException si no existe o fue eliminado
     * @throws UsuarioInactivoException si el usuario está inactivo y se intenta modificar otros campos
     * @throws EmailDuplicadoException  si el nuevo email ya está en uso por otro usuario
     */
    @Transactional
    public UsuarioResponseDTO actualizarUsuario(Long id, UsuarioRequestDTO requestDTO) {
        log.info("Actualizando usuario con ID: {}", id);
        Usuario usuario = buscarUsuarioActivoOLanzarExcepcion(id);

        // Regla: si el usuario está INACTIVO, solo se permite cambiarlo a ACTIVO
        if (usuario.getEstado() == EstadoUsuario.INACTIVO) {
            boolean soloActivando = requestDTO.getEstado() == EstadoUsuario.ACTIVO
                    && requestDTO.getNombre().equals(usuario.getNombre())
                    && requestDTO.getEmail().equals(usuario.getEmail());

            if (!soloActivando) {
                log.warn("Intento de actualizar datos de usuario INACTIVO con ID: {}", id);
                throw new UsuarioInactivoException(id);
            }
        }

        // Validar unicidad de email si cambió
        if (!requestDTO.getEmail().equals(usuario.getEmail())) {
            if (usuarioRepository.existsByEmailAndIdNot(requestDTO.getEmail(), id)) {
                throw new EmailDuplicadoException(requestDTO.getEmail());
            }
        }

        usuario.setNombre(requestDTO.getNombre());
        usuario.setEmail(requestDTO.getEmail());
        usuario.setFechaRegistro(requestDTO.getFechaRegistro());
        usuario.setEstado(requestDTO.getEstado());

        Usuario actualizado = usuarioRepository.save(usuario);
        log.info("Usuario actualizado correctamente. ID: {}", actualizado.getId());
        return UsuarioResponseDTO.fromEntity(actualizado);
    }

    /**
     * Elimina lógicamente (soft delete) un usuario, marcando eliminado=true.
     *
     * @param id ID del usuario
     * @throws UsuarioNotFoundException si el usuario no existe o ya fue eliminado
     */
    @Transactional
    public void eliminarUsuario(Long id) {
        log.info("Eliminando (soft delete) usuario con ID: {}", id);
        Usuario usuario = buscarUsuarioActivoOLanzarExcepcion(id);
        usuario.setEliminado(true);
        usuarioRepository.save(usuario);
        log.info("Usuario con ID {} marcado como eliminado", id);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // OPERACIONES ASÍNCRONAS
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Dispara el procesamiento asíncrono completo de un usuario.
     * Usa @Async para ejecutar en el ThreadPoolTaskExecutor configurado en AsyncConfig.
     *
     * La tarea incluye: envío de email + generación de PDF en paralelo.
     *
     * @param id ID del usuario a procesar
     * @return CompletableFuture con el resultado combinado de ambas tareas
     * @throws UsuarioNotFoundException si el usuario no existe
     */
    @Async("taskExecutor")
    public CompletableFuture<String> procesarUsuarioAsync(Long id) {
        log.info("[HILO: {}] Iniciando procesamiento asíncrono para usuario ID={}",
                Thread.currentThread().getName(), id);

        Usuario usuario = buscarUsuarioActivoOLanzarExcepcion(id);
        log.info("[HILO: {}] Usuario encontrado: {} <{}>",
                Thread.currentThread().getName(), usuario.getNombre(), usuario.getEmail());

        return asyncUserProcessor.procesarUsuarioCompleto(
                usuario.getId(),
                usuario.getEmail(),
                usuario.getNombre()
        );
    }

    // ─────────────────────────────────────────────────────────────────────────
    // MÉTODOS PRIVADOS DE APOYO
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Método auxiliar: busca un usuario no eliminado por ID o lanza excepción.
     */
    private Usuario buscarUsuarioActivoOLanzarExcepcion(Long id) {
        return usuarioRepository.findByIdAndNoEliminado(id)
                .orElseThrow(() -> new UsuarioNotFoundException(id));
    }
}
