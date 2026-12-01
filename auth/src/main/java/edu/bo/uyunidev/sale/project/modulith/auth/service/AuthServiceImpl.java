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
        Optional<UserEntity> user = users.findByUsername(username);
        String storedHash = user.map(UserEntity::getPasswordHash).filter(Objects::nonNull).orElse(UNMATCHABLE_HASH);
        boolean passwordMatches = passwordEncoder.matches(password, storedHash);

        UserEntity authenticated = user
                .filter(candidate -> passwordMatches && candidate.isEnabled() && candidate.getPasswordHash() != null)
                .orElseThrow(InvalidCredentialsException::new);

        return issueTokens(authenticated);
    }

    @Override
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthTokens refresh(String refreshToken) {
        RefreshTokenEntity current = Optional.ofNullable(refreshToken)
                .filter(token -> !token.isBlank())
                .map(OpaqueTokens::hash)
                .flatMap(refreshTokens::findByTokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);
        LocalDateTime now = LocalDateTime.now();
        UserEntity user = current.getUser();

        if (this.isRevoked(current)) {
            refreshTokens.revokeAllActiveOf(user.getId(), now);
            throw new InvalidRefreshTokenException();
        }
        if (this.isExpired(current, now) || !user.isEnabled()) {
            throw new InvalidRefreshTokenException();
        }

        current.setRevokedAt(now);
        return issueTokens(user);
    }

    private boolean isRevoked(RefreshTokenEntity token) {
        return token.getRevokedAt() != null;
    }

    private boolean isExpired(RefreshTokenEntity token, LocalDateTime now) {
        return !now.isBefore(token.getExpiresAt());
    }

    private AuthTokens issueTokens(UserEntity user) {
        AccessToken accessToken = jwtTokenService.issueAccessToken(user.getId().toString());
        String refreshToken = OpaqueTokens.generate();
        refreshTokens.save(newRefreshToken(user, refreshToken));

        return new AuthTokens(accessToken, refreshToken, properties.refreshTokenTtl(), mapper.toUserDto(user));
    }

    private RefreshTokenEntity newRefreshToken(UserEntity user, String rawToken) {
        LocalDateTime now = LocalDateTime.now();
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUser(user);
        token.setTokenHash(OpaqueTokens.hash(rawToken));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(properties.refreshTokenTtl()));
        return token;
    }
}
