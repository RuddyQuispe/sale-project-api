package edu.bo.uyunidev.sale.project.modulith.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.bo.uyunidev.sale.project.modulith.auth.config.AuthProperties;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.UserDto;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.RefreshTokenEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.RefreshTokenRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.security.AccessToken;
import edu.bo.uyunidev.sale.project.modulith.security.JwtTokenService;

@Service
public class AuthService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AuthProperties properties;
    private final Clock clock;
    /** Compared against when the user does not exist, so both cases take the same time. */
    private final String dummyPasswordHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService, AuthProperties properties, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.properties = properties;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthTokens login(String username, String password) {
        // 1. Buscar usuario; siempre se compara un hash para no revelar si existe por el tiempo de respuesta
        UserEntity user = users.findByUsername(username).orElse(null);
        boolean hasPassword = user != null && user.hasPassword();
        boolean passwordMatches = passwordEncoder.matches(password,
                hasPassword ? user.getPasswordHash() : dummyPasswordHash);

        // 2. Rechazar con la misma respuesta cualquier fallo
        if (!hasPassword || !passwordMatches || !user.isEnabled()) {
            throw new InvalidCredentialsException();
        }

        // 3. Emitir tokens
        return issueTokens(user);
    }

    // The reuse-detection revocation must be committed even though the request fails
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthTokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        // 1. Buscar el token (bloqueado) por su hash
        RefreshTokenEntity current = refreshTokens.findByTokenHash(OpaqueTokens.hash(rawRefreshToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        Instant now = clock.instant();
        UserEntity user = current.getUser();

        // 2. Un token ya rotado que vuelve a usarse indica robo: se revocan todas las sesiones del usuario
        if (current.isRevoked()) {
            refreshTokens.revokeAllActiveByUserId(user.getId(), now);
            throw new InvalidRefreshTokenException();
        }
        if (current.isExpired(now) || !user.isEnabled()) {
            throw new InvalidRefreshTokenException();
        }

        // 3. Rotar: el token usado queda revocado y se emite uno nuevo
        current.revoke(now);
        return issueTokens(user);
    }

    private AuthTokens issueTokens(UserEntity user) {
        Instant now = clock.instant();
        List<String> roles = user.getRoles().stream().map(Enum::name).sorted().toList();
        AccessToken accessToken = jwtTokenService.issueAccessToken(user.getId().toString(), roles);

        String refreshToken = OpaqueTokens.generate();
        refreshTokens.save(new RefreshTokenEntity(user, OpaqueTokens.hash(refreshToken), now,
                now.plus(properties.refreshTokenTtl())));

        return new AuthTokens(accessToken, refreshToken, properties.refreshTokenTtl(), UserDto.from(user));
    }
}
