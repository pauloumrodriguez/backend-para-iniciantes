package com.livro.reservas.security;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey chave;
    private final JwtProperties propriedades;
    private final Clock clock;
    private final JwtParser leitor;

    JwtService(JwtProperties propriedades, Clock clock) {
        this.chave = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(propriedades.segredo()));
        this.propriedades = propriedades;
        this.clock = clock;
        this.leitor = Jwts.parser()
                .verifyWith(chave)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    public TokenEmitido emitir(String email) {
        Instant agora = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiraEm = agora.plus(propriedades.validade());
        String token = Jwts.builder()
                .subject(email)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiraEm))
                .signWith(chave, Jwts.SIG.HS256)
                .compact();
        return new TokenEmitido(token, expiraEm);
    }

    /** Devolve o e-mail do token; lança JwtException se inválido. */
    String validarEExtrairEmail(String token) throws JwtException {
        return leitor.parseSignedClaims(token).getPayload().getSubject();
    }

    public record TokenEmitido(String token, Instant expiraEm) { }
}
