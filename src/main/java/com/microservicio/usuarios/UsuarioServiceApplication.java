package com.microservicio.usuarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Clase principal del microservicio de gestión de usuarios.
 * @EnableAsync habilita el soporte para métodos asíncronos con @Async.
 */
@SpringBootApplication
@EnableAsync
public class UsuarioServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UsuarioServiceApplication.class, args);
    }
}
