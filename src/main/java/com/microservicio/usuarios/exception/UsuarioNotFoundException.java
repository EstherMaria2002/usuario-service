package com.microservicio.usuarios.exception;

/**
 * Excepción lanzada cuando no se encuentra un usuario por su ID.
 */
public class UsuarioNotFoundException extends RuntimeException {

    private final Long usuarioId;

    public UsuarioNotFoundException(Long id) {
        super("Usuario no encontrado con ID: " + id);
        this.usuarioId = id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
