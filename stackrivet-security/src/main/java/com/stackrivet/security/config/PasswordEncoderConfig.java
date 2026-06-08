package com.stackrivet.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password encoder strategy for StackRivet.
 * <p>
 * Default: BCrypt strength 10 (a single round of cost-10 is ~100 ms on commodity
 * hardware in 2026, well within the OWASP recommendation).
 * <p>
 * For interoperability with legacy or migrated rows that already use a different
 * scheme, this returns a {@link DelegatingPasswordEncoder} so prefixed hashes
 * ({@code {bcrypt}...}, {@code {argon2}...}, etc.) are decoded transparently.
 * Newly-encoded passwords use BCrypt and gain the {@code {bcrypt}} prefix.
 */
@Configuration
public class PasswordEncoderConfig {

    /** BCrypt cost; 10 is the OWASP recommended floor. */
    public static final int BCRYPT_STRENGTH = 10;

    @Bean
    public PasswordEncoder passwordEncoder() {
        // PasswordEncoderFactories returns a DelegatingPasswordEncoder whose default
        // encoder is BCryptPasswordEncoder(strength=10). It accepts un-prefixed
        // hashes as BCrypt for backward compatibility with seed data that does not
        // carry the {bcrypt} prefix (such as our V20260601_002__seed_admin.sql).
        DelegatingPasswordEncoder delegating =
                (DelegatingPasswordEncoder) PasswordEncoderFactories.createDelegatingPasswordEncoder();
        delegating.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder(BCRYPT_STRENGTH));
        return delegating;
    }
}
