
package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.SubscriptionPlan;
import com.example.Analitik.entity.Type.SubscriptionStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class SubscriptionResponse {

    private Long id;

    private Long companyId;

    private SubscriptionPlan plan;

    private SubscriptionStatus status;

    private String currency;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private LocalDateTime createAt;

    private LocalDateTime updatedAt;
}
