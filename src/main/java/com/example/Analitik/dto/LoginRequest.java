package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.SubscriptionStatus;
import jakarta.persistence.Column;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginRequest {

    @NotNull
    private String email;

    @NotNull
    private String password;

}
