package com.microservicio.usuarios.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas unitarias del AsyncUserProcessor.
 * Verifica que las tareas se ejecuten en hilos diferentes al hilo principal
 * y que los CompletableFuture se completen correctamente.
 */
@DisplayName("AsyncUserProcessor - Pruebas Unitarias")
class AsyncUserProcessorTest {

    private AsyncUserProcessor asyncUserProcessor;
    private ExecutorService executorService;

    @BeforeEach
    void setUp() {
        executorService = Executors.newFixedThreadPool(5);
        asyncUserProcessor = new AsyncUserProcessor(executorService);
    }

    @Test
    @DisplayName("enviarEmailBienvenida debe completarse con mensaje correcto")
    void enviarEmailBienvenida_debeCompletarseExitosamente() throws Exception {
        // When
        CompletableFuture<String> futuro = asyncUserProcessor.enviarEmailBienvenida(1L, "test@example.com");
        String resultado = futuro.get(); // Esperamos a que termine

        // Then
        assertThat(resultado).contains("test@example.com");
        assertThat(resultado).contains("Email de bienvenida enviado");
    }

    @Test
    @DisplayName("enviarEmailBienvenida debe ejecutarse en un hilo diferente al principal")
    void enviarEmailBienvenida_debeEjecutarseEnOtroHilo() throws Exception {
        String hiloActual = Thread.currentThread().getName();
        final String[] hiloTarea = {null};

        // Capturamos el nombre del hilo desde dentro de la tarea
        CompletableFuture<String> futuro = asyncUserProcessor
                .enviarEmailBienvenida(1L, "test@example.com")
                .thenApply(resultado -> {
                    hiloTarea[0] = Thread.currentThread().getName();
                    return resultado;
                });

        futuro.get();

        // El hilo de la tarea debe ser diferente al hilo del test
        assertThat(hiloTarea[0]).isNotEqualTo(hiloActual);
    }

    @Test
    @DisplayName("generarReportePDF debe completarse con ruta del PDF")
    void generarReportePDF_debeCompletarseExitosamente() throws Exception {
        // When
        CompletableFuture<String> futuro = asyncUserProcessor.generarReportePDF(1L, "Test User");
        String resultado = futuro.get();

        // Then
        assertThat(resultado).contains("Reporte generado en");
        assertThat(resultado).contains("usuario_1_");
    }

    @Test
    @DisplayName("procesarUsuarioCompleto debe ejecutar email y PDF en paralelo")
    void procesarUsuarioCompleto_debeEjecutarTareasEnParalelo() throws Exception {
        long tiempoInicio = System.currentTimeMillis();

        // When - ambas tareas tardan ~2 segundos cada una
        CompletableFuture<String> futuro = asyncUserProcessor
                .procesarUsuarioCompleto(1L, "test@example.com", "Test User");
        String resultado = futuro.get();

        long duracion = System.currentTimeMillis() - tiempoInicio;

        // Then: si se ejecutan en paralelo, el total debe ser ~2s, no ~4s
        assertThat(resultado).contains("Email de bienvenida enviado");
        assertThat(resultado).contains("Reporte generado en");
        assertThat(duracion)
                .as("Las tareas paralelas deben tardar ~2s, no ~4s (serial)")
                .isLessThan(4000L);
    }
}
