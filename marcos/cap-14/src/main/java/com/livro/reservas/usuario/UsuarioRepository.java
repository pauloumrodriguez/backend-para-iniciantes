package com.livro.reservas.usuario;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // RN01 e login: a mesma expressão de ux_usuarios_email_lower
    @Query("select u from Usuario u where lower(u.email) = lower(:email)")
    Optional<Usuario> buscarPorEmail(String email);

    // RN15: buscas com trava dos administradores ativos (Capítulo 13)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from Usuario u
             where u.papel =
                   com.livro.reservas.usuario.PapelUsuario.ROLE_ADMIN
               and u.ativo
             order by u.id""")
    List<Usuario> administradoresAtivosComBloqueio();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> findByIdWithLock(Long id);
}
