
package com.example.Analitik.controller;

import com.example.Analitik.config.CustomUserDetails;
import com.example.Analitik.dto.ChangePasswordRequest;
import com.example.Analitik.dto.LoginRequest;
import com.example.Analitik.dto.RegistrationRequest;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.entity.User;
import com.example.Analitik.repository.UserRepository;
import com.example.Analitik.service.AuthService;
import com.example.Analitik.service.JwtService;
import com.example.Analitik.service.UserService;
import com.example.Analitik.redis.RedisRateLimiter;
import java.time.Duration;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import com.example.Analitik.redis.RedisTokenStorage;
import java.time.Instant;
import org.springframework.web.bind.annotation.*;
import java.util.Locale;
import java.time.Duration;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.DisabledException;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RedisRateLimiter rateLimiter;
    private final JwtDecoder jwtDecoder;
    private final RedisTokenStorage tokenStorage;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegistrationRequest request
    ) {
        String identity = request.getEmail().trim().toLowerCase();
        if (!rateLimiter.isAllowed("register", identity, 5, Duration.ofHours(1)))
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        UserResponse response = authService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        String identity = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (!rateLimiter.isAllowed(
                "login",
                identity,
                10,
                Duration.ofMinutes(15)
        )) {
            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .build();
        }

        try {

            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    identity,
                                    request.getPassword()
                            )
                    );

            CustomUserDetails userDetails =
                    (CustomUserDetails) authentication.getPrincipal();

            String token = jwtService.generateToken(userDetails);

            UserResponse user =
                    userService.getUserByEmail(identity);

            return ResponseEntity.ok(
                    new LoginResponse(token, user)
            );

        } catch (BadCredentialsException exception) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .build();

        } catch (LockedException exception) {

            return ResponseEntity
                    .status(HttpStatus.LOCKED)
                    .build();

        } catch (DisabledException exception) {

            return ResponseEntity
                    .status(HttpStatus.FORBIDDEN)
                    .build();
        }
    }


    @PutMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication
    ) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalStateException("User not found")
                );

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            return ResponseEntity.badRequest().build();
        }

        authService.changePassword(request, user);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return ResponseEntity.badRequest().build();
        try {
            var jwt = jwtDecoder.decode(authorization.substring(7));
            String tokenId = jwt.getId();
            Instant expiresAt = jwt.getExpiresAt();
            if (tokenId != null && expiresAt != null) tokenStorage.revoke(tokenId, expiresAt);
            return ResponseEntity.noContent().build();
        } catch (JwtException ex) {
            return ResponseEntity.badRequest().build();
        }
    }

    public record LoginResponse(
            String token,
            UserResponse user
    ) {}
}
