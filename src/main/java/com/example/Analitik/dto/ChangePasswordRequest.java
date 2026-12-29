package com.example.Analitik.dto;

import jakarta.persistence.Column;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangePasswordRequest {

    @NotBlank
    @Column(nullable = false, unique = true)
    private String oldPassword;
    @NotBlank
    @Column(nullable = false, unique = true)
    private String newPassword;
    @NotBlank
    @Column(nullable = false, unique = true)
    private String confirmPassword;
}
