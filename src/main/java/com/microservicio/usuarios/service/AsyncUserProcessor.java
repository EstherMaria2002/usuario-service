package com.microservicio.usuarios.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * Servicio especializado en procesamiento asíncrono de usuarios.
 *
 * Utiliza un ExecutorService personalizado con pool fijo de 5 hilos.
 * Cada tarea registra en logs el nombre del hilo que la ejecuta,
 * permitiendo verificar el comportamiento multihilo.
 *
 * Las tareas simulan procesos reales (envío de email, generación de PDF)
 * mediante Thread.sleep para representar la latencia de I/O.
 */
@Service
public class AsyncUserProcessor {

    private static final Logger log = LoggerFactory.getLogger(AsyncUserProcessor.class);

    private final ExecutorService executorService;

    public AsyncUserProcessor(@Qualifier("usuarioExecutorService") ExecutorService executorService) {
        this.executorService = executorService;
    }

    /**
     * Simula el envío de un email de bienvenida al usuario recién creado.
     * Se ejecuta en un hilo del pool personalizado y retorna un CompletableFuture.
     *
     * @param usuarioId ID del usuario
     * @param email     Dirección de correo destino
     * @return CompletableFuture con mensaje de resultado
     */
    public CompletableFuture<String> enviarEmailBienvenida(Long usuarioId, String email) {
        log.info("[HILO PRINCIPAL: {}] Iniciando tarea asíncrona de email para usuario ID={}",
                Thread.currentThread().getName(), usuarioId);

        return CompletableFuture.supplyAsync(() -> {
            String hiloActual = Thread.currentThread().getName();
            log.info("[HILO ASYNC: {}] ▶ Comenzando envío de email a: {}", hiloActual, email);

            try {
                // Simula la latencia de conectarse a un servidor SMTP
                log.debug("[HILO ASYNC: {}] Conectando al servidor SMTP...", hiloActual);
                Thread.sleep(2000);

                // Simula el proceso de construcción y envío del email
                log.info("[HILO ASYNC: {}] ✉ Email enviado exitosamente a {} (usuario ID={})",
                        hiloActual, email, usuarioId);

                return String.format("Email de bienvenida enviado a %s [hilo: %s]", email, hiloActual);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("[HILO ASYNC: {}] ✗ Tarea interrumpida para usuario ID={}", hiloActual, usuarioId);
                throw new RuntimeException("Tarea de envío de email interrumpida", e);
            }
        }, executorService);
    }

    /**
     * Simula la generación de un reporte PDF del usuario.
     * Se ejecuta en un hilo separado del pool.
     *
     * @param usuarioId ID del usuario
     * @param nombre    Nombre del usuario para el reporte
     * @return CompletableFuture con la ruta del PDF generado (simulada)
     */
    public CompletableFuture<String> generarReportePDF(Long usuarioId, String nombre) {
        log.info("[HILO PRINCIPAL: {}] Iniciando generación de PDF para usuario ID={}",
                Thread.currentThread().getName(), usuarioId);

        return CompletableFuture.supplyAsync(() -> {
            String hiloActual = Thread.currentThread().getName();
            log.info("[HILO ASYNC: {}] ▶ Generando reporte PDF para: {}", hiloActual, nombre);

            try {
                // Simula el tiempo de generación de un PDF con JasperReports/iText
                log.debug("[HILO ASYNC: {}] Compilando plantilla del reporte...", hiloActual);
                Thread.sleep(2000);

                String rutaPdf = String.format("/reportes/usuario_%d_%s.pdf", usuarioId,
                        System.currentTimeMillis());

                log.info("[HILO ASYNC: {}] ✓ PDF generado: {} [usuario ID={}]",
                        hiloActual, rutaPdf, usuarioId);

                return String.format("Reporte generado en %s [hilo: %s]", rutaPdf, hiloActual);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("[HILO ASYNC: {}] ✗ Generación de PDF interrumpida para usuario ID={}",
                        hiloActual, usuarioId);
                throw new RuntimeException("Tarea de generación de PDF interrumpida", e);
            }
        }, executorService);
    }

    /**
     * Ejecuta múltiples tareas en paralelo para un usuario usando CompletableFuture.allOf.
     * Demuestra la composición de tareas asíncronas concurrentes.
     *
     * @param usuarioId ID del usuario
     * @param email     Email del usuario
     * @param nombre    Nombre del usuario
     * @return CompletableFuture que completa cuando TODAS las tareas han terminado
     */
    public CompletableFuture<String> procesarUsuarioCompleto(Long usuarioId, String email, String nombre) {
        log.info("[HILO PRINCIPAL: {}] Iniciando procesamiento completo paralelo para usuario ID={}",
                Thread.currentThread().getName(), usuarioId);

        CompletableFuture<String> tareaEmail = enviarEmailBienvenida(usuarioId, email);
        CompletableFuture<String> tareaPdf = generarReportePDF(usuarioId, nombre);

        return CompletableFuture.allOf(tareaEmail, tareaPdf)
                .thenApply(v -> {
                    String resultadoEmail = tareaEmail.join();
                    String resultadoPdf = tareaPdf.join();
                    String resumen = String.format(
                            "Procesamiento completo: [%s] | [%s]", resultadoEmail, resultadoPdf);
                    log.info("[HILO: {}] ✓ Todas las tareas completadas para usuario ID={}: {}",
                            Thread.currentThread().getName(), usuarioId, resumen);
                    return resumen;
                });
    }
}
