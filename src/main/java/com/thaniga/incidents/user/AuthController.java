package com.thaniga.incidents.user;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    // 72 is the most bytes BCrypt can hash.
    public record RegisterRequest(@NotBlank @Size(max = 100) String fullName,
                                  @NotBlank @Email @Size(max = 150) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password) { }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) { }

    public record DemoRequest(@NotNull Role role) { }

    public record Session(String token, String fullName, Role role) { }

    public record Options(boolean demo) { }

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final NimbusJwtEncoder tokens;
    private final boolean demo;
    private final String dummyHash;

    public AuthController(UserRepository users, PasswordEncoder passwords, SecretKey key,
                          @Value("${app.demo}") boolean demo) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.demo = demo;
        this.dummyHash = passwords.encode("no-such-user");
    }

    @GetMapping("/options")
    Options options() {
        return new Options(demo);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Session register(@Valid @RequestBody RegisterRequest request) {
        String email = normalise(request.email());
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        // The role is fixed here, so nobody can sign up as an engineer.
        return session(users.save(new User(request.fullName().trim(), email,
                passwords.encode(request.password()), Role.REPORTER)));
    }

    @PostMapping("/login")
    Session login(@Valid @RequestBody LoginRequest request) {
        User user = users.findByEmail(normalise(request.email())).orElse(null);
        // Always run one hash check, so response time doesn't reveal which emails exist.
        boolean matches = passwords.matches(request.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
        }
        return session(user);
    }

    /** One-click sign-in for people trying the public demo. Exists only when DEMO_MODE is on. */
    @PostMapping("/demo")
    Session demo(@Valid @RequestBody DemoRequest request) {
        if (!demo) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo sign-in is off");
        }
        return session(users.findByEmail(demoEmail(request.role())).orElseThrow());
    }

    public static String demoEmail(Role role) {
        return "demo-" + role.name().toLowerCase(Locale.ROOT) + "@example.com";
    }

    public static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private Session session(User user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.getId().toString()).claim("role", user.getRole().name())
                .issuedAt(now).expiresAt(now.plus(Duration.ofHours(2))).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = tokens.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new Session(token, user.getFullName(), user.getRole());
    }
}
