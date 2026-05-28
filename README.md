# Microservicio de Gestión de Usuarios

Microservicio REST construido con **Spring Boot 3.3**, **PostgreSQL**, **Java 17** y soporte completo de procesamiento **asíncrono multihilo** mediante `@Async`, `ThreadPoolTaskExecutor` y `CompletableFuture`.

---

## Estructura del proyecto

```
usuario-service/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/microservicio/usuarios/
    │   │   ├── UsuarioServiceApplication.java       ← Clase principal + @EnableAsync
    │   │   ├── config/
    │   │   │   └── AsyncConfig.java                 ← Pool de hilos personalizado
    │   │   ├── controller/
    │   │   │   └── UsuarioController.java           ← Endpoints REST
    │   │   ├── dto/
    │   │   │   ├── AsyncTaskResponseDTO.java
    │   │   │   ├── UsuarioRequestDTO.java           ← Entrada con @Valid
    │   │   │   └── UsuarioResponseDTO.java          ← Salida (sin exponer entidad)
    │   │   ├── entity/
    │   │   │   └── Usuario.java                     ← Entidad JPA + soft delete
    │   │   ├── exception/
    │   │   │   ├── EmailDuplicadoException.java
    │   │   │   ├── GlobalExceptionHandler.java      ← @ControllerAdvice
    │   │   │   ├── UsuarioInactivoException.java
    │   │   │   └── UsuarioNotFoundException.java
    │   │   ├── repository/
    │   │   │   └── UsuarioRepository.java           ← JPA + consultas personalizadas
    │   │   └── service/
    │   │       ├── AsyncUserProcessor.java          ← CompletableFuture + ExecutorService
    │   │       └── UsuarioService.java              ← Lógica de negocio + @Async
    │   └── resources/
    │       ├── application.yml                      ← Config PostgreSQL + async pool
    │       └── application-test.yml                 ← Config H2 para tests
    └── test/
        └── java/com/microservicio/usuarios/
            ├── controller/
            │   ├── UsuarioControllerTest.java       ← @WebMvcTest (capa web aislada)
            │   └── UsuarioControllerIntegrationTest.java ← @SpringBootTest + Testcontainers
            └── service/
                ├── AsyncUserProcessorTest.java      ← Pruebas multihilo
                └── UsuarioServiceTest.java          ← Unitarias con Mockito
```

---

## Requisitos previos

- **Java 17+** (`java -version`)
- **Maven 3.8+** (`mvn -version`)
- **Docker** (para PostgreSQL y Testcontainers)

---

## 1. Levantar PostgreSQL con Docker

```bash
# Crear y levantar el contenedor de PostgreSQL
docker run -d \
  --name usuarios-postgres \
  -e POSTGRES_DB=usuarios_db \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -p 5432:5432 \
  postgres:15-alpine

# Verificar que el contenedor está corriendo
docker ps

# Ver los logs del contenedor
docker logs usuarios-postgres

# Conectarse a la base de datos (opcional)
docker exec -it usuarios-postgres psql -U postgres -d usuarios_db
```

Detener y eliminar el contenedor cuando termines:
```bash
docker stop usuarios-postgres
docker rm usuarios-postgres
```

---

## 2. Ejecutar el microservicio

```bash
# Clonar / entrar al directorio
cd usuario-service

# Compilar sin ejecutar pruebas
mvn clean compile

# Ejecutar la aplicación
mvn spring-boot:run

# Alternativa: generar el JAR y ejecutarlo
mvn clean package -DskipTests
java -jar target/usuario-service-1.0.0.jar
```

La API estará disponible en: **http://localhost:8080**

Health check: http://localhost:8080/actuator/health

---

## 3. Ejecutar las pruebas

```bash
# Todas las pruebas (requiere Docker para Testcontainers)
mvn test

# Solo pruebas unitarias (sin Docker)
mvn test -Dtest="UsuarioServiceTest,AsyncUserProcessorTest,UsuarioControllerTest"

# Solo pruebas de integración con Testcontainers (requiere Docker)
mvn test -Dtest="UsuarioControllerIntegrationTest"

# Con reporte de cobertura (si tienes JaCoCo configurado)
mvn verify

# Ver resultados detallados
mvn test -Dsurefire.useFile=false
```

---

## 4. API REST — Ejemplos cURL

### Crear usuario
```bash
curl -s -X POST http://localhost:8080/api/usuarios \
  -H "Content-Type: application/json" \
  -d '{
    "nombre": "Ana García",
    "email": "ana@example.com",
    "fechaRegistro": "2024-01-15T10:00:00",
    "estado": "ACTIVO"
  }' | jq .
```

### Obtener usuario por ID
```bash
curl -s http://localhost:8080/api/usuarios/1 | jq .
```

### Listar todos los usuarios (paginado)
```bash
# Página 0, 10 elementos, ordenado por fecha de creación descendente
curl -s "http://localhost:8080/api/usuarios?page=0&size=10&sortBy=fechaCreacion&sortDir=desc" | jq .
```

### Actualizar usuario
```bash
curl -s -X PUT http://localhost:8080/api/usuarios/1 \
  -H "Content-Type: application/json" \
  -d '{
    "nombre": "Ana García Modificada",
    "email": "ana.modificada@example.com",
    "fechaRegistro": "2024-01-15T10:00:00",
    "estado": "ACTIVO"
  }' | jq .
```

### Eliminar usuario (soft delete)
```bash
curl -s -X DELETE http://localhost:8080/api/usuarios/1 -w "\nHTTP Status: %{http_code}\n"
```

### Disparar tarea asíncrona
```bash
# Debe responder inmediatamente con HTTP 202
curl -s -X POST http://localhost:8080/api/usuarios/1/procesar-async | jq .
```

Respuesta esperada:
```json
{
  "mensaje": "Tarea asíncrona iniciada correctamente",
  "usuarioId": 1,
  "estado": "PROCESANDO"
}
```

---

## 5. Verificar el comportamiento multihilo en logs

Cuando ejecutas el endpoint `/procesar-async`, verás en los logs algo similar a:

```
[http-nio-8080-exec-3]  POST /api/usuarios/1/procesar-async - Disparando tarea asíncrona [hilo: http-nio-8080-exec-3]
[async-usuario-1]        Iniciando procesamiento asíncrono para usuario ID=1
[async-usuario-1]        Usuario encontrado: Ana García <ana@example.com>
[async-usuario-1]        Iniciando generación de PDF para usuario ID=1
[async-usuario-1]        Iniciando tarea asíncrona de email para usuario ID=1
[usuario-pool-25]        ▶ Comenzando envío de email a: ana@example.com
[usuario-pool-26]        ▶ Generando reporte PDF para: Ana García
... 2 segundos después ...
[usuario-pool-25]        ✉ Email enviado exitosamente a ana@example.com
[usuario-pool-26]        ✓ PDF generado: /reportes/usuario_1_xxx.pdf
```

Puntos clave a observar:
- El hilo HTTP (`http-nio-8080-exec-3`) responde el 202 **inmediatamente**
- El `@Async` transfiere la ejecución al pool `async-usuario-1`
- Los dos sub-procesos (email y PDF) corren en hilos **distintos** del `ExecutorService` (`usuario-pool-25` y `usuario-pool-26`) **en paralelo**

---

## 6. Respuestas de error estándar

| Situación | HTTP | Cuerpo |
|-----------|------|--------|
| Usuario no encontrado | 404 | `{"error": "NOT_FOUND", ...}` |
| Email duplicado | 409 | `{"error": "CONFLICT", ...}` |
| Usuario inactivo | 422 | `{"error": "UNPROCESSABLE_ENTITY", ...}` |
| Validación fallida | 400 | `{"errores": {"campo": "mensaje"}, ...}` |
| Error interno | 500 | `{"error": "INTERNAL_SERVER_ERROR", ...}` |

---

## 7. Reglas de negocio

- El **email** debe ser único y tener formato válido (`usuario@dominio.ext`)
- El campo `estado` acepta solo: `ACTIVO` o `INACTIVO`
- **Soft delete**: `DELETE` no elimina el registro, solo pone `eliminado=true`
- No se pueden actualizar datos de un usuario **INACTIVO**, excepto para reactivarlo (cambiar `estado` a `ACTIVO` sin modificar otros campos)
- La tarea asíncrona ejecuta envío de email + generación de PDF **en paralelo**, ambos en hilos del pool personalizado

---

## 8. Variables de entorno (override en producción)

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://prod-host:5432/usuarios_db
export SPRING_DATASOURCE_USERNAME=prod_user
export SPRING_DATASOURCE_PASSWORD=prod_password

java -jar usuario-service-1.0.0.jar
```
