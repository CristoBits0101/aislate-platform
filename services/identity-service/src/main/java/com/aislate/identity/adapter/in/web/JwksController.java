package com.aislate.identity.adapter.in.web;

import java.math.BigInteger;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aislate.identity.adapter.out.security.RsaKeyProvider;

/**
 * Exposes the RS256 public key as a JSON Web Key Set.
 *
 * <p>Other services validate access tokens offline by fetching
 * {@code /.well-known/jwks.json}, so the private key never leaves this
 * service. The JWK is built by hand from the RSA public key parameters.</p>
 */
@RestController
public class JwksController {

    private final Map<String, Object> jwks;

    public JwksController(RsaKeyProvider keyProvider) {
        RSAPublicKey publicKey = keyProvider.publicKey();
        this.jwks = Map.of("keys", List.of(Map.of(
                "kty", "RSA",
                "use", "sig",
                "alg", "RS256",
                "kid", keyProvider.keyId(),
                "n", base64Url(publicKey.getModulus()),
                "e", base64Url(publicKey.getPublicExponent()))));
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return jwks;
    }

    /** Encodes a big integer as unsigned big-endian base64url per RFC 7518. */
    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
