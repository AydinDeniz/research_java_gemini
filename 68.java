package com.siemens.gpt.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * Main Spring Boot application class.
 * @EnableRedisHttpSession enables Spring Session to use Redis for HTTP session management.
 * This annotation automatically configures a Redis-backed HttpSession.
 */
@SpringBootApplication
@EnableRedisHttpSession 
public class SpringRedisAuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringRedisAuthApplication.class, args);
    }

}
package com.siemens.gpt.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Configures Spring Security for the application.
 * - Defines URL access rules.
 * - Configures form-based login and logout.
 * - Sets up session management, including inactivity timeout.
 */
@Configuration
@EnableWebSecurity
public class WebSecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                // Allow public access to login page and static resources (CSS, JS)
                .requestMatchers("/login", "/css/**", "/js/**").permitAll() 
                // All other requests require authentication
                .anyRequest().authenticated() 
            )
            .formLogin(form -> form
                .loginPage("/login") // Specify custom login page URL
                .defaultSuccessUrl("/dashboard", true) // Redirect to dashboard after successful login
                .permitAll() // Allow everyone to access the login form
            )
            .logout(logout -> logout
                .logoutUrl("/logout") // URL to trigger logout (POST request)
                .logoutSuccessUrl("/login?logout") // Redirect to login page with logout message
                .invalidateHttpSession(true) // Invalidate HTTP session upon logout
                .deleteCookies("JSESSIONID") // Delete session cookie
                .permitAll() // Allow everyone to logout
            )
            .sessionManagement(session -> session
                // Enforce single session per user (optional, can be removed)
                .maximumSessions(1) 
                // If true, new login prevents old. If false, old session is invalidated.
                .maxSessionsPreventsLogin(false) 
                // Redirect URL when a session is invalid (e.g., due to timeout or concurrent login)
                .invalidSessionUrl("/login?expired") 
                // Create session only if necessary
                .sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.IF_REQUIRED) 
                // Protect against session fixation attacks by migrating session ID
                .sessionFixation().migrateSession() 
            );
        return http.build();
    }

    /**
     * Configures an in-memory user for demonstration purposes.
     * In a real production application, this would be replaced by a custom
     * UserDetailsService that fetches user details from a database or an
     * external identity provider (e.g., LDAP, OAuth2).
     */
    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails user = User.withDefaultPasswordEncoder() // For production, use BCryptPasswordEncoder
            .username("user")
            .password("password")
            .roles("USER")
            .build();
        return new InMemoryUserDetailsManager(user);
    }

    /**
     * Required for Spring Session to properly handle HttpSession lifecycle events
     * (like session creation and destruction), which is crucial for Redis session management.
     */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
package com.siemens.gpt.auth.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller for handling login page requests.
 * Spring Security automatically handles the POST /login and /logout requests,
 * so explicit @PostMapping methods are not needed here.
 */
@Controller
public class AuthController {

    @GetMapping("/login")
    public String login() {
        // This method simply returns the name of the Thymeleaf template for the login page.
        return "login"; // Renders src/main/resources/templates/login.html
    }
}
package com.siemens.gpt.auth.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpSession;

/**
 * Controller for the protected dashboard page.
 * Accessible only to authenticated users.
 */
@Controller
public class HomeController {

    @GetMapping("/dashboard")
    public String dashboard(Model model, HttpSession session) {
        // Retrieve authentication details from the SecurityContext
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        
        // Add user and session information to the model for display in the Thymeleaf template
        model.addAttribute("username", username);
        model.addAttribute("sessionId", session.getId());
        model.addAttribute("sessionMaxInactiveInterval", session.getMaxInactiveInterval());
        
        // Return the name of the Thymeleaf template for the dashboard page.
        return "dashboard"; // Renders src/main/resources/templates/dashboard.html
    }
}