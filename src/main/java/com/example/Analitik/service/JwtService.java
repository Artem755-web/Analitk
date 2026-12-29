package com.example.Analitik.service;

import com.example.Analitik.config.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class JwtService {

    @Value("${app.security.jwt.expiration}")
    private long expiration;
    private final JwtEncoder jwtEncoder;

    public String generateToken(CustomUserDetails userDetails){

        Instant now = Instant.now();

        String role = userDetails.getAuthorities()
                .iterator()
                .next()
                .getAuthority();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("analitik")
                .issuedAt(now)
                .expiresAt(now.plusMillis(expiration))
                .subject(userDetails.getUsername())
                .id(java.util.UUID.randomUUID().toString())
                .claim("userId", userDetails.getUserId())
                .claim("roles", List.of(role))
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();

    }
}
