package com.microservicio.usuarios.dto;

import com.microservicio.usuarios.entity.Usuario;
import com.microservicio.usuarios.entity.Usuario.EstadoUsuario;
import lombok.*;

import java.time.LocalDateTime;

/**
 * DTO de salida que se envía al cliente.
 * Nunca expone la entidad directamente ni campos internos como 'eliminado'.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsuarioResponseDTO {

    private Long id;
    private String nombre;
    private String email;
    private LocalDateTime fechaRegistro;
    private EstadoUsuario estado;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;

    /**
     * Método estático de conversión de entidad a DTO.
     * Centraliza el mapeo para evitar duplicación en el servicio.
     */
    public static UsuarioResponseDTO fromEntity(Usuario usuario) {
        return UsuarioResponseDTO.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .email(usuario.getEmail())
                .fechaRegistro(usuario.getFechaRegistro())
                .estado(usuario.getEstado())
                .fechaCreacion(usuario.getFechaCreacion())
                .fechaActualizacion(usuario.getFechaActualizacion())
                .build();
    }
}
