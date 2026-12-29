package com.example.Analitik.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.checkerframework.checker.units.qual.N;

import java.time.LocalDateTime;

@Getter
@Setter
public class RegistrationRequest {

    @NotNull
    private String username;

    @NotNull
    private String email;

    @NotNull
    @NotBlank
    @Size(min = 12, max = 128)
    private String password;

    @NotNull
    private String firstName;
    @NotNull
    private String lastName;

}
