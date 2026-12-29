
package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SubscriptionRequest {

    @NotNull
    private SubscriptionPlan plan;
}
