package com.microservicio.usuarios.exception;

/**
 * Excepción lanzada cuando se intenta registrar un email que ya existe.
 */
public class EmailDuplicadoException extends RuntimeException {

    private final String email;

    public EmailDuplicadoException(String email) {
        super("Ya existe un usuario registrado con el email: " + email);
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}
