package com.peersphere.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import com.peersphere.identity.config.JwtProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

/**
 * Tokens are signed with RS256. Only this service holds the private key; the gateway and
 * other services verify tokens with the public key served at /.well-known/jwks.json.
 */
@Configuration
public class KeyConfig {

    private static final Logger log = LoggerFactory.getLogger(KeyConfig.class);

    @Bean
    RsaKeys rsaKeys(JwtProperties properties) throws IOException, NoSuchAlgorithmException {
        boolean hasPrivate = StringUtils.hasText(properties.privateKeyPath());
        boolean hasPublic = StringUtils.hasText(properties.publicKeyPath());
        if (hasPrivate != hasPublic) {
            throw new IllegalStateException("Set both JWT_PRIVATE_KEY_PATH and JWT_PUBLIC_KEY_PATH, or neither");
        }
        if (!hasPrivate) {
            log.warn("No JWT key files configured. Using a temporary key pair: tokens stop working on restart.");
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            return new RsaKeys((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
        }
        try (InputStream publicPem = Files.newInputStream(Path.of(properties.publicKeyPath()));
             InputStream privatePem = Files.newInputStream(Path.of(properties.privateKeyPath()))) {
            return new RsaKeys(RsaKeyConverters.x509().convert(publicPem),
                    RsaKeyConverters.pkcs8().convert(privatePem));
        }
    }

    @Bean
    RSAKey signingJwk(RsaKeys keys) throws JOSEException {
        return new RSAKey.Builder(keys.publicKey())
                .privateKey(keys.privateKey())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .keyIDFromThumbprint()
                .build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey signingJwk) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<SecurityContext>(new JWKSet(signingJwk)));
    }

    @Bean
    JwtDecoder jwtDecoder(RsaKeys keys, JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(keys.publicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }
}
