package com.microservicio.usuarios.controller;

import com.microservicio.usuarios.dto.AsyncTaskResponseDTO;
import com.microservicio.usuarios.dto.UsuarioRequestDTO;
import com.microservicio.usuarios.dto.UsuarioResponseDTO;
import com.microservicio.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.CompletableFuture;

/**
 * Controlador REST para la gestión de usuarios.
 *
 * Expone los endpoints bajo el path base /api/usuarios.
 * Delega toda la lógica de negocio al UsuarioService.
 * No expone entidades directamente: usa DTOs para entrada y salida.
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private static final Logger log = LoggerFactory.getLogger(UsuarioController.class);

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /**
     * POST /api/usuarios
     * Crea un nuevo usuario.
     * Retorna 201 CREATED con el usuario creado en el body.
     */
    @PostMapping
    public ResponseEntity<UsuarioResponseDTO> crearUsuario(
            @Valid @RequestBody UsuarioRequestDTO requestDTO) {
        log.info("POST /api/usuarios - Creando usuario con email: {}", requestDTO.getEmail());
        UsuarioResponseDTO respuesta = usuarioService.crearUsuario(requestDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    /**
     * GET /api/usuarios/{id}
     * Obtiene un usuario por su ID.
     * Retorna 200 OK con el usuario, o 404 si no existe.
     */
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponseDTO> obtenerPorId(@PathVariable Long id) {
        log.info("GET /api/usuarios/{}", id);
        UsuarioResponseDTO respuesta = usuarioService.obtenerPorId(id);
        return ResponseEntity.ok(respuesta);
    }

    /**
     * GET /api/usuarios?page=0&size=10&sort=fechaCreacion,desc
     * Lista todos los usuarios con paginación.
     * Retorna 200 OK con la página de usuarios.
     */
    @GetMapping
    public ResponseEntity<Page<UsuarioResponseDTO>> listarUsuarios(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "fechaCreacion") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        log.info("GET /api/usuarios - page={}, size={}, sort={},{}", page, size, sortBy, sortDir);

        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        Page<UsuarioResponseDTO> respuesta = usuarioService.listarUsuarios(pageable);
        return ResponseEntity.ok(respuesta);
    }

    /**
     * PUT /api/usuarios/{id}
     * Actualiza un usuario existente.
     * Retorna 200 OK con el usuario actualizado.
     */
    @PutMapping("/{id}")
    public ResponseEntity<UsuarioResponseDTO> actualizarUsuario(
            @PathVariable Long id,
            @Valid @RequestBody UsuarioRequestDTO requestDTO) {
        log.info("PUT /api/usuarios/{} - Actualizando usuario", id);
        UsuarioResponseDTO respuesta = usuarioService.actualizarUsuario(id, requestDTO);
        return ResponseEntity.ok(respuesta);
    }

    /**
     * DELETE /api/usuarios/{id}
     * Elimina lógicamente (soft delete) un usuario.
     * Retorna 204 NO CONTENT si la operación fue exitosa.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable Long id) {
        log.info("DELETE /api/usuarios/{} - Eliminando usuario (soft delete)", id);
        usuarioService.eliminarUsuario(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * POST /api/usuarios/{id}/procesar-async
     * Dispara el procesamiento asíncrono de un usuario (email + PDF).
     * Retorna inmediatamente con 202 ACCEPTED.
     * La tarea se ejecuta en segundo plano en otro hilo.
     */
    @PostMapping("/{id}/procesar-async")
    public ResponseEntity<AsyncTaskResponseDTO> procesarAsync(@PathVariable Long id) {
        log.info("POST /api/usuarios/{}/procesar-async - Disparando tarea asíncrona [hilo: {}]",
                id, Thread.currentThread().getName());

        // La tarea se ejecuta en segundo plano; no bloqueamos el hilo HTTP
        CompletableFuture<String> tarea = usuarioService.procesarUsuarioAsync(id);

        // Callback no bloqueante para loguear el resultado cuando termine
        tarea.whenComplete((resultado, error) -> {
            if (error != null) {
                log.error("Tarea asíncrona para usuario ID={} falló: {}", id, error.getMessage());
            } else {
                log.info("Tarea asíncrona para usuario ID={} completada: {}", id, resultado);
            }
        });

        // Devolvemos 202 inmediatamente sin esperar a que termine la tarea
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(AsyncTaskResponseDTO.aceptado(id));
    }
}
