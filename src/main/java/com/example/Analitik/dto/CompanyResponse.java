
package com.example.Analitik.dto;

import lombok.*;

import java.time.LocalDateTime;

@Builder
@NoArgsConstructor
@Getter
@Setter
@AllArgsConstructor
public class CompanyResponse {

    private Long id;

    private String name;

    private String description;

    private String industry;

    private String country;

    private String currency;

    private LocalDateTime createdAt;
}
