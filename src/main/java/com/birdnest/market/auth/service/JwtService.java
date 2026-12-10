package com.birdnest.market.auth.service;

import com.birdnest.market.account.entity.Role;
import com.birdnest.market.auth.config.JwtProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

/** Creates the access and refresh tokens and checks the refresh tokens. */
@Service
public class JwtService {

  /** Value of the {@code typ} claim of an access token. */
  public static final String TYPE_ACCESS = "access";

  /** Value of the {@code typ} claim of a refresh token. */
  public static final String TYPE_REFRESH = "refresh";

  /** Name of the claim that holds the token type. */
  public static final String CLAIM_TYPE = "typ";

  /** Name of the claim that holds the role. */
  public static final String CLAIM_ROLE = "role";

  private static final String ERROR_CODE = "invalid_token";
  private static final String ERROR_TEXT = "Wrong token type.";

  private final JwtEncoder encoder;
  private final JwtProperties properties;
  private final Clock clock;
  private final JwtDecoder refreshDecoder;

  /**
   * Creates the service.
   *
   * @param encoder signs the tokens
   * @param properties token lifetimes and the secret
   * @param clock the clock for issue and expiry times
   */
  public JwtService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.clock = clock;
    this.refreshDecoder = decoder(properties.signingKey(), TYPE_REFRESH, clock);
  }

  /**
   * Creates an access token for a user.
   *
   * @param userId id of the user, becomes the subject
   * @param role role of the user, becomes the role claim
   * @return the signed token
   */
  public String createAccessToken(Long userId, Role role) {
    Instant now = Instant.now(clock);
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .subject(String.valueOf(userId))
        .claim(CLAIM_ROLE, role.name())
        .claim(CLAIM_TYPE, TYPE_ACCESS)
        .issuedAt(now)
        .expiresAt(now.plus(properties.getAccessTtl()))
        .build();
    return encode(claims);
  }

  /**
   * Creates a refresh token. Its ID is the ID of the stored row.
   *
   * @param userId id of the user, becomes the subject
   * @param tokenId ID of the refresh token row, becomes the jti claim
   * @param issuedAt time of issue
   * @param expiresAt time of expiry
   * @return the signed token
   */
  public String createRefreshToken(Long userId, UUID tokenId, Instant issuedAt,
      Instant expiresAt) {
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .subject(String.valueOf(userId))
        .id(tokenId.toString())
        .claim(CLAIM_TYPE, TYPE_REFRESH)
        .issuedAt(issuedAt)
        .expiresAt(expiresAt)
        .build();
    return encode(claims);
  }

  /**
   * Checks a refresh token: signature, expiry, and typ claim.
   *
   * @param token the token text
   * @return the claims of the token
   * @throws org.springframework.security.oauth2.jwt.JwtException when the token is not valid
   */
  public Jwt parseRefreshToken(String token) {
    return refreshDecoder.decode(token);
  }

  /**
   * Builds a decoder for one token type. It checks the signature, the expiry with zero clock
   * skew, and the typ claim.
   *
   * @param key the signing key
   * @param type the expected typ claim
   * @param clock the clock for the expiry check
   * @return the decoder
   */
  public static NimbusJwtDecoder decoder(SecretKey key, String type, Clock clock) {
    JwtTimestampValidator timestamp = new JwtTimestampValidator(Duration.ZERO);
    timestamp.setClock(clock);
    List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
    validators.add(timestamp);
    validators.add(typeIs(type));
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<Jwt>(validators));
    return decoder;
  }

  private static OAuth2TokenValidator<Jwt> typeIs(String type) {
    return token -> type.equals(token.getClaimAsString(CLAIM_TYPE))
        ? OAuth2TokenValidatorResult.success()
        : OAuth2TokenValidatorResult.failure(new OAuth2Error(ERROR_CODE, ERROR_TEXT, null));
  }

  private String encode(JwtClaimsSet claims) {
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }
}
