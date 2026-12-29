package com.example.Analitik.dto;

import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Type.Acceptable;
import com.example.Analitik.entity.Type.SubscriptionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.OneToMany;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class UserRequest {

    @NotNull
    private String username;

    @NotNull
    private String email;

    @NotNull
    private String password;
    @NotNull
    private String first_Name;
    @NotNull
    private String last_Name;
    @OneToMany
    private Company company;
    private Acceptable acceptable;

    @Column(nullable = false, length = 50)
    private SubscriptionStatus status;
}
