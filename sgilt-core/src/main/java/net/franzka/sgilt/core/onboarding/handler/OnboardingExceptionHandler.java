package net.franzka.sgilt.core.onboarding.handler;

import io.jsonwebtoken.JwtException;
import jakarta.persistence.EntityNotFoundException;
import net.franzka.sgilt.core.onboarding.dto.TokenExpiredResponseDto;
import net.franzka.sgilt.core.onboarding.exception.InvalidTokenException;
import net.franzka.sgilt.core.onboarding.exception.TokenAlreadyUsedException;
import net.franzka.sgilt.core.onboarding.exception.TokenCancelledException;
import net.franzka.sgilt.core.onboarding.exception.TokenExpiredException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class OnboardingExceptionHandler {

    @ExceptionHandler(TokenExpiredException.class)
    public ResponseEntity<TokenExpiredResponseDto> handleTokenExpired(TokenExpiredException ex) {
        return ResponseEntity.status(HttpStatus.GONE).body(new TokenExpiredResponseDto(ex.getFlow()));
    }

    @ExceptionHandler(TokenAlreadyUsedException.class)
    public ResponseEntity<Void> handleTokenAlreadyUsed(TokenAlreadyUsedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    // 409 — conflit avec l'état existant : une demande plus récente a remplacé ce lien
    @ExceptionHandler(TokenCancelledException.class)
    public ResponseEntity<Void> handleTokenCancelled(TokenCancelledException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<Void> handleInvalidToken(InvalidTokenException ex) {
        return ResponseEntity.badRequest().build();
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Void> handleEntityNotFound(EntityNotFoundException ex) {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(JwtException.class)
    public ResponseEntity<Void> handleJwtException(JwtException ex) {
        return ResponseEntity.badRequest().build();
    }
}
