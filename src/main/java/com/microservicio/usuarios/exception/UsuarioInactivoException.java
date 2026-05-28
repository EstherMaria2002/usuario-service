package com.microservicio.usuarios.exception;

/**
 * Excepción lanzada cuando se intenta actualizar un usuario INACTIVO
 * en una operación que no permite esa acción.
 */
public class UsuarioInactivoException extends RuntimeException {

    private final Long usuarioId;

    public UsuarioInactivoException(Long id) {
        super("No se puede actualizar el usuario con ID " + id + " porque está INACTIVO");
        this.usuarioId = id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
