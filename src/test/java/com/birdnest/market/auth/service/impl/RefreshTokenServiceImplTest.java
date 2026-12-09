package com.birdnest.market.auth.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.birdnest.market.auth.config.JwtProperties;
import com.birdnest.market.auth.entity.RefreshToken;
import com.birdnest.market.auth.repository.RefreshTokenRepository;
import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.auth.service.RefreshTokenService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Unit tests of the refresh token service with a mocked repository and a fixed clock. */
class RefreshTokenServiceImplTest {

  private static final Long USER_ID = 1L;
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final Instant EARLIER = NOW.minus(Duration.ofDays(1));
  private static final Duration LATER_OFFSET = Duration.ofHours(1);
  private static final Duration REFRESH_TTL = Duration.ofDays(7);
  private static final String REFRESH_TOKEN = "refresh-token";
  private static final UUID TOKEN_ID = UUID.fromString("5b1f0c7e-3a2d-4e8f-9c61-0d2b7a4e8f10");
  private static final UUID OTHER_TOKEN_ID =
      UUID.fromString("0a9e8d7c-6b5a-4f3e-8d2c-1b0a9f8e7d6c");

  private RefreshTokenRepository repository;
  private JwtService jwtService;
  private JwtProperties properties;
  private RefreshTokenService service;

  @BeforeEach
  void setUp() {
    repository = mock(RefreshTokenRepository.class);
    jwtService = mock(JwtService.class);
    properties = new JwtProperties();
    properties.setRefreshTtl(REFRESH_TTL);
    service = new RefreshTokenServiceImpl(repository, jwtService, properties,
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void issueStoresRowWithExpiry() {
    when(jwtService.createRefreshToken(any(Long.class), any(UUID.class), any(Instant.class),
        any(Instant.class))).thenReturn(REFRESH_TOKEN);

    String token = service.issue(USER_ID);

    ArgumentCaptor<UUID> jti = ArgumentCaptor.forClass(UUID.class);
    verify(jwtService).createRefreshToken(eq(USER_ID), jti.capture(), eq(NOW),
        eq(NOW.plus(REFRESH_TTL)));
    ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
    verify(repository).save(saved.capture());
    RefreshToken row = saved.getValue();
    assertEquals(REFRESH_TOKEN, token);
    assertEquals(jti.getValue(), row.getId());
    assertEquals(USER_ID, row.getUserId());
    assertEquals(NOW.plus(REFRESH_TTL), row.getExpiresAt());
    assertEquals(NOW, row.getCreatedAt());
  }

  @Test
  void revokeSetsRevokedAtOnce() {
    RefreshToken token = new RefreshToken(TOKEN_ID, USER_ID, NOW.plus(REFRESH_TTL), EARLIER);

    service.revoke(token);
    RefreshTokenService later = new RefreshTokenServiceImpl(repository, jwtService, properties,
        Clock.fixed(NOW.plus(LATER_OFFSET), ZoneOffset.UTC));
    later.revoke(token);

    assertEquals(NOW, token.getRevokedAt());
    verify(repository, times(1)).save(token);
  }

  @Test
  void revokeAllRevokesOnlyActiveTokensOfUser() {
    RefreshToken active = new RefreshToken(TOKEN_ID, USER_ID, NOW.plus(REFRESH_TTL), EARLIER);
    RefreshToken alreadyRevoked =
        new RefreshToken(OTHER_TOKEN_ID, USER_ID, NOW.plus(REFRESH_TTL), EARLIER);
    alreadyRevoked.setRevokedAt(EARLIER);
    when(repository.findByUserIdAndRevokedAtIsNull(USER_ID))
        .thenReturn(Collections.singletonList(active));

    service.revokeAll(USER_ID);

    assertEquals(NOW, active.getRevokedAt());
    assertEquals(EARLIER, alreadyRevoked.getRevokedAt());
    verify(repository).findByUserIdAndRevokedAtIsNull(USER_ID);
    verifyNoMoreInteractions(repository);
  }
}
