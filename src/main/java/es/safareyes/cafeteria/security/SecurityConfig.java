package es.safareyes.cafeteria.security;

import es.safareyes.cafeteria.servicios.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    SecurityFilterChain cadenaApi(HttpSecurity http,
                                  UsuarioService service,
                                  JWTService jwtService
                                  // TODO integración: descomentar al crear ApiKeyFilter (y añadir la clave al .env)
                                  // , @Value("${integracion.api-key}") String apiKey
                                  ) throws Exception {
        return http
                // usa el bean corsConfigurationSource; va antes de la autorización para que el OPTIONS sin token no dé 401
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // sin esto, un 403 se reenvía a /error como anónimo y acaba saliendo como 401
                        .requestMatchers("/error").permitAll()

                        // SOLO ADMIN (antes que la regla pública de /productos/*)
                        .requestMatchers(HttpMethod.GET, "/api/v1/productos/retirados").hasRole("ADMIN")

                        // PÚBLICAS
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/registro", "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias", "/api/v1/alergenos").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/productos", "/api/v1/productos/*").permitAll()

                        // TODO integración: sin JWT; la cabecera X-API-KEY la comprueba ApiKeyFilter
                        // .requestMatchers("/api/v1/integracion/**").permitAll()

                        // ADMIN o BARISTA
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/categorias/*/disponibilidad").hasAnyRole("ADMIN", "BARISTA")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/productos/*/disponibilidad").hasAnyRole("ADMIN", "BARISTA")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/estado").hasAnyRole("ADMIN", "BARISTA")

                        // SOLO ADMIN
                        .requestMatchers(HttpMethod.POST, "/api/v1/productos").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/productos/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/productos/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/categorias", "/api/v1/alergenos").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/categorias/*", "/api/v1/alergenos/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/cupones").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/cupones").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/informes/ventas-dia").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/informes/productos-top").hasRole("ADMIN")

                        // BARISTA o CLIENTE
                        .requestMatchers(HttpMethod.POST, "/api/v1/pedidos").hasAnyRole("BARISTA", "CLIENTE")

                        // SOLO CLIENTE
                        .requestMatchers(HttpMethod.GET, "/api/v1/cupones/mios").hasRole("CLIENTE")

                        // CUALQUIER USUARIO LOGUEADO
                        .requestMatchers(HttpMethod.POST, "/api/v1/cupones/validar").authenticated()
                        // un cliente solo ve sus pedidos: lo controla PedidoService
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos", "/api/v1/pedidos/*").authenticated()

                        .anyRequest().authenticated())
                // 401 sin token o con token no válido, 403 sin el rol necesario; ambos con formato ProblemDetail
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((peticion, respuesta, ex) -> responder(peticion, respuesta,
                                HttpStatus.UNAUTHORIZED, "No autenticado",
                                "Falta el token o no es válido (sin token, firma incorrecta o caducado)"))
                        .accessDeniedHandler((peticion, respuesta, ex) -> responder(peticion, respuesta,
                                HttpStatus.FORBIDDEN, "Acceso denegado",
                                "Tu rol no tiene permiso para esta operación")))
                // TODO integración: descomentar al crear ApiKeyFilter
                // .addFilterBefore(new ApiKeyFilter(apiKey),
                //                  UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JWTFilter(jwtService, service),
                                 UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    // CORS: el navegador solo deja llamar a la API desde los orígenes de app.cors.origenes
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.origenes}") List<String> origenes) {

        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(origenes);
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuracion.setExposedHeaders(List.of("Location"));
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", configuracion);
        return fuente;
    }

    // Los errores de los filtros no pasan por ErrorGlobalController: mismo formato ProblemDetail escrito a mano
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class).build();

    static void responder(HttpServletRequest peticion, HttpServletResponse respuesta, HttpStatus estado,
                                  String titulo, String detalle) throws IOException {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setInstance(URI.create(peticion.getRequestURI()));
        problema.setProperty("timestamp", LocalDateTime.now());

        respuesta.setStatus(estado.value());
        respuesta.setContentType("application/problem+json");
        MAPPER.writeValue(respuesta.getOutputStream(), problema);
    }
}
