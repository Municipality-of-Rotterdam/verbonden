package nl.rotterdam.verbonden.core.config;

import nl.rotterdam.verbonden.core.identity.Roles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring Security configuration.
 *
 * <p>Two filter chains are defined:
 * <ol>
 *   <li><b>Admin chain</b> ({@code /beheer/**}): protects the administration section.
 *       Administrators are configured via the {@code beheer.gebruikers} property.</li>
 *   <li><b>Burger chain</b> (everything else): protects citizen-facing pages.
 *       Uses a mock DigiD login page for development/test.
 *       For production, replace the {@code exceptionHandling} entry point with
 *       {@code .oauth2Login(...)} to integrate a real OIDC/DigiD provider.</li>
 * </ol>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; img-src 'self' data:";

    /**
     * Comma-separated list of {@code gebruikersnaam:wachtwoord} pairs for administrators.
     * Falls back to a default development account when not configured.
     */
    @Value("${beheer.gebruikers:}")
    private String gebruikersConfig;

    /**
     * Comma-separated list of {@code gebruikersnaam:wachtwoord} pairs for auditors (role {@code AUDIT}): they only
     * see the audit log, not the administration itself. No fallback account.
     */
    @Value("${beheer.auditors:}")
    private String auditorsConfig;

    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider;
    private final ObjectProvider<BurgerSecurityCustomizer> burgerSecurityCustomizerProvider;
    private final ObjectProvider<AdminSecurityCustomizer> adminSecurityCustomizerProvider;

    SecurityConfig(ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider,
            ObjectProvider<BurgerSecurityCustomizer> burgerSecurityCustomizerProvider,
            ObjectProvider<AdminSecurityCustomizer> adminSecurityCustomizerProvider) {
        this.clientRegistrationRepositoryProvider = clientRegistrationRepositoryProvider;
        this.burgerSecurityCustomizerProvider = burgerSecurityCustomizerProvider;
        this.adminSecurityCustomizerProvider = adminSecurityCustomizerProvider;
    }

    /**
     * Security filter chain for the /beheer administration section.
     * Uses Spring Security's built-in form login. The login page is served at /login,
     * which is also included in this chain's matcher so it is handled correctly.
     *
     * <p>An {@link AdminSecurityCustomizer} bean, if present, is applied last, so an
     * adapter module can grant roles such as {@code ROLE_BEHEER} or {@code ROLE_BABS} through another route (e.g. an
     * upstream gateway header identifying internal users) alongside form login.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) {
        http
                .securityMatcher(new OrRequestMatcher(
                        PathPatternRequestMatcher.withDefaults().matcher("/beheer/**"),
                        PathPatternRequestMatcher.withDefaults().matcher("/login"),
                        PathPatternRequestMatcher.withDefaults().matcher("/login/**"),
                        PathPatternRequestMatcher.withDefaults().matcher("/logout")
                ))
                // Apache Wicket 10 has its own CSRF protection; disable Spring Security's to avoid conflicts.
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        // URLs bevatten dossier-UUID's (o.a. de uitnodigingslink): niet naar andere sites lekken.
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/login/**").permitAll()
                        // Welke rol welke pagina mag openen, bepaalt Wicket via @AuthorizeInstantiation
                        .requestMatchers("/beheer/**").authenticated()
                        .anyRequest().permitAll()
                )
                .formLogin(form -> form
                        .defaultSuccessUrl("/beheer", true)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/logout"))
                        .logoutSuccessUrl("/login")
                        .permitAll()
                );

        AdminSecurityCustomizer adminSecurityCustomizer = adminSecurityCustomizerProvider.getIfAvailable();
        if (adminSecurityCustomizer != null) {
            adminSecurityCustomizer.customize(http);
        }

        return http.build();
    }

    /**
     * Security filter chain for citizen-facing pages.
     *
     * <p>Requires authentication for all pages except {@code /inloggen} (where a
     * {@code BurgerLoginPageMount} adapter, e.g. the mock DigiD login page, is mounted),
     * the {@code /error} page and static Wicket resources. Unauthenticated visitors are redirected to
     * {@code /inloggen}.
     *
     * <p>This chain is composable: when a {@link ClientRegistrationRepository} bean is
     * present on the classpath (brought in by a production adapter module), OIDC login
     * via {@code .oauth2Login(...)} is added alongside the mock-login route — see
     * "Mock-login blijft werken naast OIDC" in {@code docs/modularize-app.md}. A
     * {@link BurgerSecurityCustomizer} bean, if present, is applied last, so an adapter
     * module can register e.g. a pre-authentication filter fed by an upstream gateway
     * header.
     *
     * <p>Access is gated on the {@code ROLE_BURGER} authority rather than plain
     * {@code authenticated()}, because a pre-authentication filter may populate the
     * {@code SecurityContext} even for anonymous visitors (to expose "anonymous" as a
     * distinct, inspectable identity) — {@code authenticated()} would then never be false.
     * Every login path (mock login, {@code BurgerSecurityCustomizer}) must therefore grant
     * {@code ROLE_BURGER} for a real citizen; once real OIDC/DigiD login is wired in here,
     * its authorities need to be mapped onto {@code ROLE_BURGER} too.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain burgerSecurityFilterChain(HttpSecurity http) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        // URLs bevatten dossier-UUID's (o.a. de uitnodigingslink): niet naar andere sites lekken.
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/inloggen", "/inloggen/**").permitAll()
                        // Foutpagina: anders wordt een fout op een publieke pagina (bijv. tijdens inloggen) naar /inloggen omgeleid
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/wicket/resource/**").permitAll()
                        // Afbeeldingen van trouwboekjes: ook zichtbaar in beheer, voor medewerkers zonder ROLE_BURGER
                        .requestMatchers("/trouwboekjes/**").permitAll()
                        .requestMatchers("/trouwlocaties/**").permitAll()
                        // Statische afbeeldingen (o.a. het logo in het beheermenu)
                        .requestMatchers("/images/**").permitAll()
                        .requestMatchers("/actuator", "/actuator/**").permitAll()
                        .anyRequest().hasRole("BURGER")
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/inloggen"))
                )
                .logout(logout -> logout
                        .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/uitloggen"))
                        .logoutSuccessUrl("/inloggen")
                        .permitAll()
                );

        ClientRegistrationRepository clientRegistrationRepository = clientRegistrationRepositoryProvider.getIfAvailable();
        if (clientRegistrationRepository != null) {
            // Na het inloggen terug naar de opgevraagde pagina (bijv. de uitnodigingslink), anders naar "/"
            http.oauth2Login(oauth2 -> oauth2.defaultSuccessUrl("/"));
        }

        BurgerSecurityCustomizer burgerSecurityCustomizer = burgerSecurityCustomizerProvider.getIfAvailable();
        if (burgerSecurityCustomizer != null) {
            burgerSecurityCustomizer.customize(http);
        }

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        List<UserDetails> users = new ArrayList<>(gebruikers(gebruikersConfig, Roles.BEHEER));
        boolean geenBeheerders = users.isEmpty();
        users.addAll(gebruikers(auditorsConfig, Roles.AUDIT));

        if (geenBeheerders) {
            // Default fallback account for development – always override via beheer.gebruikers.
            log.warn("No beheer.gebruikers configured – falling back to default development "
                    + "account 'beheerder'. Do NOT use this in production.");
            users.add(User.builder()
                    .username("beheerder")
                    .password("{noop}rotterdam")
                    .roles(Roles.BEHEER)
                    .build());
        }

        return new InMemoryUserDetailsManager(users);
    }

    private static List<UserDetails> gebruikers(String config, String rol) {
        List<UserDetails> users = new ArrayList<>();
        if (config == null || config.isBlank()) {
            return users;
        }
        for (String entry : config.split(",")) {
            String[] parts = entry.trim().split(":", 2);
            if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                // Passwords may carry an encoding prefix ({noop}, {bcrypt}, …).
                // Plain passwords without a prefix are treated as {noop} (clear text),
                // which is acceptable for local development.  Use {bcrypt} hashes in
                // production; e.g. beheer.gebruikers=alice:{bcrypt}$2a$10$…
                String rawPassword = parts[1].trim();
                String encodedPassword = rawPassword.startsWith("{")
                        ? rawPassword
                        : "{noop}" + rawPassword;
                users.add(User.builder()
                        .username(parts[0].trim())
                        .password(encodedPassword)
                        .roles(rol)
                        .build());
            }
        }
        return users;
    }
}
