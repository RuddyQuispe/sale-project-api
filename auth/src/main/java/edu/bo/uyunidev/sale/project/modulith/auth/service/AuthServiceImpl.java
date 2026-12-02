package edu.bo.uyunidev.sale.project.modulith.auth.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import edu.bo.uyunidev.sale.project.modulith.auth.config.AuthProperties;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.AuthTokens;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.RefreshTokenEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidCredentialsException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidRefreshTokenException;
import edu.bo.uyunidev.sale.project.modulith.auth.mapper.AuthMapper;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.RefreshTokenRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthService;
import edu.bo.uyunidev.sale.project.modulith.security.AccessToken;
import edu.bo.uyunidev.sale.project.modulith.security.JwtTokenService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class AuthServiceImpl implements AuthService {

    /**
     * Compared against when the user has no password, so response time does not reveal whether it exists.
     */
    private static final String UNMATCHABLE_HASH =
            PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(UUID.randomUUID().toString());

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AuthProperties properties;
    private final AuthMapper mapper;

    @Override
    @Transactional
    public AuthTokens login(String username, String password) {
        Optional<UserEntity> user = this.users.findByUsername(username);
        String storedHash = user.map(UserEntity::getPasswordHash).orElse(UNMATCHABLE_HASH);
        boolean passwordMatches = this.passwordEncoder.matches(password, storedHash);

        UserEntity authenticated = user
                .filter(candidate -> passwordMatches && Boolean.TRUE.equals(candidate.getEnabled()) && candidate.getPasswordHash() != null)
                .orElseThrow(InvalidCredentialsException::new);

        return this.issueTokens(authenticated, UUID.randomUUID());
    }

    @Override
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthTokens refresh(String refreshToken) {
        RefreshTokenEntity current = Optional.ofNullable(refreshToken)
                .filter(token -> !token.isBlank())
                .map(OpaqueTokens::hash)
                .flatMap(this.refreshTokens::findByTokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);
        LocalDateTime now = LocalDateTime.now();
        UserEntity user = current.getUser();

        if (current.getRevokedAt() != null) {
            this.refreshTokens.revokeAllActiveOf(user.getId(), now);
            throw new InvalidRefreshTokenException();
        }
        if (!now.isBefore(current.getExpiresAt()) || !Boolean.TRUE.equals(user.getEnabled())) {
            throw new InvalidRefreshTokenException();
        }

        current.setRevokedAt(now);
        return this.issueTokens(user, current.getSessionId());
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        this.refreshTokens.findByTokenHash(OpaqueTokens.hash(refreshToken))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> token.setRevokedAt(LocalDateTime.now()));
    }

    private AuthTokens issueTokens(UserEntity user, UUID sessionId) {
        AccessToken accessToken = this.jwtTokenService.issueAccessToken(user.getId().toString(), sessionId.toString());
        String refreshToken = OpaqueTokens.generate();
        LocalDateTime now = LocalDateTime.now();
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUser(user);
        token.setSessionId(sessionId);
        token.setTokenHash(OpaqueTokens.hash(refreshToken));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(this.properties.refreshTokenTtl()));
        this.refreshTokens.save(token);

        return new AuthTokens(accessToken, refreshToken, this.properties.refreshTokenTtl(), this.mapper.toUserDto(user),
                sessionId.toString());
    }
}
