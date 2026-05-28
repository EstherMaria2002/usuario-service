package com.microservicio.usuarios.dto;

import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * DTO de entrada para crear o actualizar un usuario.
 * Incluye validaciones con Jakarta Validation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioRequestDTO {

    @NotBlank(message = "El nombre no puede estar vacío")
    @Size(min = 2, max = 100, message = "El nombre debe tener entre 2 y 100 caracteres")
    private String nombre;

    @NotBlank(message = "El email no puede estar vacío")
    @Pattern(
        regexp = "^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$",
        message = "El formato del email no es válido"
    )
    @Size(max = 150, message = "El email no puede superar 150 caracteres")
    private String email;

    @NotNull(message = "La fecha de registro es obligatoria")
    private LocalDateTime fechaRegistro;

    @NotNull(message = "El estado es obligatorio (ACTIVO o INACTIVO)")
    private EstadoUsuario estado;
}
