package com.birdnest.market.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.account.entity.Role;
import com.birdnest.market.auth.config.JwtProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Unit tests of the JWT service: token claims and the expiry of the tokens. */
class JwtServiceTest {

  private static final String SECRET = "unit-test-secret-0123456789abcdefghijklmnop";
  private static final String SUBJECT = "7";
  private static final long USER_ID = 7L;
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final Duration ACCESS_TTL = Duration.ofMinutes(30);
  private static final Duration REFRESH_TTL = Duration.ofDays(7);
  private static final Duration ONE_SECOND = Duration.ofSeconds(1);

  private JwtProperties properties;
  private SecretKey key;
  private JwtService service;

  @BeforeEach
  void setUp() {
    properties = new JwtProperties();
    properties.setSecret(SECRET);
    properties.setAccessTtl(ACCESS_TTL);
    properties.setRefreshTtl(REFRESH_TTL);
    key = properties.signingKey();
    JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
    service = new JwtService(encoder, properties, fixedClock(NOW));
  }

  @Test
  void accessTokenHasRoleAndType() {
    String token = service.createAccessToken(USER_ID, Role.ADMIN);

    Jwt jwt = accessDecoder(NOW).decode(token);

    assertEquals(SUBJECT, jwt.getSubject());
    assertEquals(Role.ADMIN.name(), jwt.getClaimAsString(JwtService.CLAIM_ROLE));
    assertEquals(JwtService.TYPE_ACCESS, jwt.getClaimAsString(JwtService.CLAIM_TYPE));
    assertThrows(JwtException.class, () -> service.parseRefreshToken(token));
  }

  @Test
  void refreshTokenHasJti() {
    UUID id = UUID.randomUUID();
    String token = service.createRefreshToken(USER_ID, id, NOW, NOW.plus(REFRESH_TTL));

    Jwt jwt = service.parseRefreshToken(token);

    assertEquals(id.toString(), jwt.getId());
    assertEquals(JwtService.TYPE_REFRESH, jwt.getClaimAsString(JwtService.CLAIM_TYPE));
    assertThrows(JwtException.class, () -> accessDecoder(NOW).decode(token));
  }

  @Test
  void tokensExpireByConfig() {
    String token = service.createAccessToken(USER_ID, Role.USER);
    Instant expiresAt = NOW.plus(ACCESS_TTL);

    Jwt jwt = accessDecoder(NOW).decode(token);
    assertEquals(expiresAt, jwt.getExpiresAt());
    accessDecoder(expiresAt.minus(ONE_SECOND)).decode(token);
    assertThrows(JwtException.class,
        () -> accessDecoder(expiresAt.plus(ONE_SECOND)).decode(token));
  }

  private JwtDecoder accessDecoder(Instant at) {
    return JwtService.decoder(key, JwtService.TYPE_ACCESS, fixedClock(at));
  }

  private static Clock fixedClock(Instant at) {
    return Clock.fixed(at, ZoneOffset.UTC);
  }
}
