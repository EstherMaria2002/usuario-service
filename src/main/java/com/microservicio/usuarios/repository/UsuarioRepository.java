package com.microservicio.usuarios.repository;

import com.microservicio.usuarios.entity.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para la entidad Usuario.
 * Todos los métodos de consulta filtran automáticamente los usuarios eliminados
 * (soft delete) mediante la condición eliminado = false.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Busca un usuario activo (no eliminado) por su ID.
     */
    @Query("SELECT u FROM Usuario u WHERE u.id = :id AND u.eliminado = false")
    Optional<Usuario> findByIdAndNoEliminado(@Param("id") Long id);

    /**
     * Busca un usuario por email sin importar si está eliminado.
     * Usado para validar unicidad de email.
     */
    Optional<Usuario> findByEmail(String email);

    /**
     * Verifica si existe un usuario con ese email que NO haya sido eliminado.
     */
    @Query("SELECT COUNT(u) > 0 FROM Usuario u WHERE u.email = :email AND u.eliminado = false")
    boolean existsByEmailAndNoEliminado(@Param("email") String email);

    /**
     * Lista paginada de usuarios no eliminados.
     */
    @Query("SELECT u FROM Usuario u WHERE u.eliminado = false ORDER BY u.fechaCreacion DESC")
    Page<Usuario> findAllNoEliminados(Pageable pageable);

    /**
     * Verifica si existe un usuario con ese email (distinto ID) para validación en actualización.
     */
    @Query("SELECT COUNT(u) > 0 FROM Usuario u WHERE u.email = :email AND u.id != :id AND u.eliminado = false")
    boolean existsByEmailAndIdNot(@Param("email") String email, @Param("id") Long id);
}
