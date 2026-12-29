package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.SubscriptionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UserResponse {


    private Long id;

    private String firstName;
    private String lastName;
    private String email;

    @Column(nullable = false, length = 50)
    private SubscriptionStatus status;


}
