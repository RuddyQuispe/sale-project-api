package edu.bo.uyunidev.sale.project.modulith.auth.spec;

import edu.bo.uyunidev.sale.project.modulith.auth.dto.AuthTokens;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidCredentialsException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidRefreshTokenException;

public interface AuthService {

    /**
     * Authenticates the user and opens a session.
     *
     * @throws InvalidCredentialsException for an unknown user, a wrong password or a disabled account
     */
    AuthTokens login(String username, String password);

    /**
     * Rotates the refresh token: the given one is revoked and a new pair is issued. Reusing an already
     * rotated token is treated as theft and revokes every session of its user.
     *
     * @throws InvalidRefreshTokenException when the token is missing, unknown, revoked or expired
     */
    AuthTokens refresh(String refreshToken);

    /**
     * Ends the session of the given refresh token. Missing, unknown or already revoked tokens are ignored, so the
     * client always ends logged out. Other sessions of the user stay open.
     */
    void logout(String refreshToken);
}
