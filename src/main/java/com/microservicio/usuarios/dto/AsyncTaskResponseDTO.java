package com.microservicio.usuarios.dto;

import lombok.*;

/**
 * DTO que representa la respuesta al disparar una tarea asíncrona.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AsyncTaskResponseDTO {

    private String mensaje;
    private Long usuarioId;
    private String estado;

    public static AsyncTaskResponseDTO aceptado(Long usuarioId) {
        return AsyncTaskResponseDTO.builder()
                .mensaje("Tarea asíncrona iniciada correctamente")
                .usuarioId(usuarioId)
                .estado("PROCESANDO")
                .build();
    }
}
