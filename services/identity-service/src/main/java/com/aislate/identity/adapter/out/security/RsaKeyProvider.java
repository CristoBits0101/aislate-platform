package com.aislate.identity.adapter.out.security;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Provides the RS256 signing key pair.
 *
 * <p>When PEM material is supplied through configuration (environment
 * variables in production) it is loaded; otherwise an ephemeral 2048-bit
 * key pair is generated at startup, which is convenient for development but
 * invalidates issued tokens on restart.</p>
 */
@Component
public class RsaKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(RsaKeyProvider.class);

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;
    private final String keyId;

    public RsaKeyProvider(
            @Value("${identity.security.jwt.private-key-pem:}") String privateKeyPem,
            @Value("${identity.security.jwt.public-key-pem:}") String publicKeyPem) {
        try {
            if (!privateKeyPem.isBlank() && !publicKeyPem.isBlank()) {
                KeyFactory keyFactory = KeyFactory.getInstance("RSA");
                this.privateKey = (RSAPrivateKey) keyFactory.generatePrivate(
                        new PKCS8EncodedKeySpec(decodePem(privateKeyPem)));
                this.publicKey = (RSAPublicKey) keyFactory.generatePublic(
                        new X509EncodedKeySpec(decodePem(publicKeyPem)));
                log.info("Loaded RS256 key pair from configuration");
            } else {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                KeyPair keyPair = generator.generateKeyPair();
                this.privateKey = (RSAPrivateKey) keyPair.getPrivate();
                this.publicKey = (RSAPublicKey) keyPair.getPublic();
                log.warn("Generated ephemeral RS256 key pair; tokens will not survive a restart");
            }
            this.keyId = fingerprint(publicKey.getEncoded());
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize RS256 key pair", e);
        }
    }

    public RSAPrivateKey privateKey() {
        return privateKey;
    }

    public RSAPublicKey publicKey() {
        return publicKey;
    }

    /** Stable identifier of the current key, exposed as JWK {@code kid}. */
    public String keyId() {
        return keyId;
    }

    private static byte[] decodePem(String pem) {
        String body = pem
                .replaceAll("-----BEGIN [A-Z ]+-----", "")
                .replaceAll("-----END [A-Z ]+-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(body);
    }

    private static String fingerprint(byte[] encodedKey) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(encodedKey);
        return HexFormat.of().formatHex(digest, 0, 8);
    }
}
