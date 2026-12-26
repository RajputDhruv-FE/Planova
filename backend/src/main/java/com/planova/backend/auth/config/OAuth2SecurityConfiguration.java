package com.planova.backend.auth.config;

import com.planova.backend.auth.controller.GoogleOAuthCompletion;
import com.planova.backend.auth.security.GoogleAuthorizationRequests;
import com.planova.backend.auth.security.GoogleOAuthBoundary;
import com.planova.backend.auth.security.LoginRateLimiter;
import com.planova.backend.auth.security.OriginPolicy;
import com.planova.backend.auth.security.RefreshTokens;
import com.planova.backend.auth.security.TransientGoogleClients;
import com.planova.backend.auth.service.ExternalIdentityService;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class OAuth2SecurityConfiguration {
    @Bean
    @Order(1)
    SecurityFilterChain googleChain(HttpSecurity http, ObjectProvider<ClientRegistration> configured,
                                    RefreshTokens random, ExternalIdentityService identities,
                                    LoginRateLimiter limiter, OriginPolicy origins) throws Exception {
        // Always declare our chain to back off Boot's default whole-application login.
        http.formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()));
        ClientRegistration registration = configured.getIfAvailable();
        if (registration == null) {
            return http.securityMatcher(request -> false).build();
        }
        InMemoryClientRegistrationRepository clients = new InMemoryClientRegistrationRepository(registration);
        GoogleAuthorizationRequests requests = new GoogleAuthorizationRequests(random);
        GoogleOAuthCompletion completion = new GoogleOAuthCompletion(registration.getClientId(), identities);
        DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(
                clients, "/oauth2/authorization");
        return http.securityMatcher(GoogleAuthorizationRequests.START, GoogleAuthorizationRequests.CALLBACK)
                .addFilterBefore(new GoogleOAuthBoundary(resolver, requests, completion, limiter, origins),
                        OAuth2AuthorizationRequestRedirectFilter.class)
                .oauth2Login(login -> login.clientRegistrationRepository(clients)
                        .loginPage("/login")
                        .tokenEndpoint(token -> token.accessTokenResponseClient(exchangeClient()))
                        .authorizedClientRepository(new TransientGoogleClients())
                        .securityContextRepository(new NullSecurityContextRepository())
                        .authorizationEndpoint(endpoint -> endpoint.authorizationRequestRepository(requests))
                        .userInfoEndpoint(endpoint -> endpoint.oidcUserService(request -> {
                            // Validate before Spring constructs an authorized client. No UserInfo network call.
                            String subject = request.getIdToken().getSubject();
                            if (subject == null || subject.isBlank()) {
                                throw new OAuth2AuthenticationException("invalid_id_token");
                            }
                            return new DefaultOidcUser(List.of(new OidcUserAuthority(request.getIdToken())),
                                    request.getIdToken());
                        }))
                        .successHandler(completion::success).failureHandler(completion::failure))
                .build();
    }

    private RestClientAuthorizationCodeTokenResponseClient exchangeClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        RestClient client = RestClient.builder().requestFactory(factory)
                .configureMessageConverters(converters -> converters.addCustomConverter(
                        new OAuth2AccessTokenResponseHttpMessageConverter()))
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler()).build();
        RestClientAuthorizationCodeTokenResponseClient exchange = new RestClientAuthorizationCodeTokenResponseClient();
        exchange.setRestClient(client);
        return exchange;
    }
}
