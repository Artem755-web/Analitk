
package com.example.Analitik.repository;

import com.example.Analitik.entity.Subscription;
import com.example.Analitik.entity.Type.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository
        extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByIdAndCompany_Id(
            Long id,
            Long companyId
    );

    Optional<Subscription> findByCompany_IdAndStatus(
            Long companyId,
            SubscriptionStatus status
    );

    Optional<Subscription> findFirstByCompany_IdOrderByCreatedAtDesc(
            Long companyId
    );

    List<Subscription> findAllByCompany_Id(Long companyId);

    // findByFirstPeriod() поки не додаємо:
    // у Subscription немає поля firstPeriod.
}
