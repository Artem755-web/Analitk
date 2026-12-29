
package com.example.Analitik.repository;

import com.example.Analitik.entity.User;
import com.example.Analitik.entity.Type.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    // Користувачі, які належать до компанії
    List<User> findAllByUserCompanies_Company_Id(Long companyId);

    // Завантаження користувача разом із його компаніями
    @Query("""
        SELECT DISTINCT u
        FROM User u
        LEFT JOIN FETCH u.userCompanies uc
        LEFT JOIN FETCH uc.company
        WHERE u.id = :id
    """)
    Optional<User> findWithCompaniesById(@Param("id") Long id);

    List<User> findAllByRole(Role role);

    boolean existsByEmailAndIdNot(String email, Long id);

    List<User> findAllByCreatedAtBetween(
            LocalDateTime start,
            LocalDateTime end
    );

    // Перевірка належності користувача до компанії
    @Query("""
        SELECT CASE WHEN COUNT(uc) > 0 THEN true ELSE false END
        FROM UserCompanies uc
        WHERE uc.user.id = :userId
        AND uc.company.id = :companyId
    """)
    boolean existsByIdAndCompany_Id(
            @Param("userId") Long userId,
            @Param("companyId") Long companyId
    );

    Optional<User> findByFirstName(String firstName);

    Optional<User> findByLastname(String lastname);
}
