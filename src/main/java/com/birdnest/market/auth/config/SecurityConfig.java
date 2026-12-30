package com.birdnest.market.auth.config;

import com.birdnest.market.auth.service.JwtService;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import java.io.IOException;
import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Web security: stateless JWT login, public paths, role rules, and JSON errors for 401 and 403. */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

  private static final String[] PUBLIC_POST_PATHS = {
    "/api/accounts/register",
    "/api/auth/login",
    "/api/auth/refresh",
    "/api/auth/forgot-password",
    "/api/auth/reset-password",
  };
  private static final String[] PUBLIC_GET_PATHS = {
    "/api/listings",
    "/api/listings/*",
    "/api/stores/*",
    "/api/locations/**",
    "/api/tags",
  };
  private static final String HEALTH_PATH = "/actuator/health";
  private static final String ADMIN_PATHS = "/api/admin/**";
  private static final String ADMIN_ROLE = "ADMIN";
  private static final String ROLE_PREFIX = "ROLE_";

  /**
   * Builds the security rules for every request.
   *
   * @param http the HTTP security builder
   * @param jwtDecoder checks the access tokens
   * @param mapper writes the JSON error bodies
   * @param corsProperties the CORS settings with the allowed origins
   * @return the filter chain
   * @throws Exception when the chain cannot be built
   */
  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder,
      ObjectMapper mapper, CorsProperties corsProperties) throws Exception {
    AuthenticationEntryPoint entryPoint =
        (request, response, ex) -> writeError(mapper, response, ErrorCode.UNAUTHENTICATED);
    AccessDeniedHandler deniedHandler =
        (request, response, ex) -> writeError(mapper, response, ErrorCode.FORBIDDEN);
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(jwt -> Collections.<GrantedAuthority>singletonList(
        new SimpleGrantedAuthority(ROLE_PREFIX + jwt.getClaimAsString(JwtService.CLAIM_ROLE))));

    http.cors().configurationSource(corsSource(corsProperties))
        .and()
        .csrf().disable()
        .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        .and()
        .authorizeRequests()
        .antMatchers(HttpMethod.POST, PUBLIC_POST_PATHS).permitAll()
        .antMatchers(HttpMethod.GET, HEALTH_PATH).permitAll()
        .antMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
        .antMatchers(ADMIN_PATHS).hasRole(ADMIN_ROLE)
        .anyRequest().authenticated()
        .and()
        .exceptionHandling()
        .authenticationEntryPoint(entryPoint)
        .accessDeniedHandler(deniedHandler)
        .and()
        .oauth2ResourceServer()
        .authenticationEntryPoint(entryPoint)
        .accessDeniedHandler(deniedHandler)
        .jwt()
        .decoder(jwtDecoder)
        .jwtAuthenticationConverter(converter);
    return http.build();
  }

  /**
   * Returns the password encoder for the stored password and code hashes.
   *
   * @param strength the BCrypt cost
   * @return the encoder
   */
  @Bean
  public PasswordEncoder passwordEncoder(@Value("${app.security.bcrypt-strength}") int strength) {
    return new BCryptPasswordEncoder(strength);
  }

  /**
   * Returns the encoder that signs the tokens with HS256.
   *
   * @param properties the JWT settings with the secret
   * @return the encoder
   */
  @Bean
  public JwtEncoder jwtEncoder(JwtProperties properties) {
    return new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(properties.signingKey()));
  }

  /**
   * Returns the decoder for access tokens. It is the only decoder bean.
   *
   * @param properties the JWT settings with the secret
   * @param clock the clock for the expiry check
   * @return the decoder
   */
  @Bean
  public JwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
    return JwtService.decoder(properties.signingKey(), JwtService.TYPE_ACCESS, clock);
  }

  /** Builds the CORS rules. With no configured origin, no origin is allowed. */
  private static CorsConfigurationSource corsSource(CorsProperties properties) {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(properties.getAllowedOrigins());
    config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE"));
    config.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type"));
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }

  private static void writeError(ObjectMapper mapper, HttpServletResponse response,
      ErrorCode code) throws IOException {
    response.setStatus(code.getStatus().value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    mapper.writeValue(response.getWriter(),
        new ErrorResponse(code.getCode(), code.getMessage(), null));
  }
}
