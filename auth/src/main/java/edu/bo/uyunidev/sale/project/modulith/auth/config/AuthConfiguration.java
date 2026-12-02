package edu.bo.uyunidev.sale.project.modulith.auth.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.encrypt.AesGcmBytesEncryptor;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({AuthProperties.class, MfaProperties.class})
class AuthConfiguration {

    /** Hashes are stored as "{bcrypt}..." so the algorithm can be upgraded without breaking existing users. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * AES-256-GCM with a random IV per value; the key is derived once (PBKDF2, deliberately slow) from the
     * configured password and salt, which is why this is a single shared bean.
     */
    @Bean
    BytesEncryptor mfaSecretEncryptor(MfaProperties properties) {
        return AesGcmBytesEncryptor.withPassword(properties.encryptionPassword(), properties.encryptionSalt()).build();
    }
}
