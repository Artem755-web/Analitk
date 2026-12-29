
package com.example.Analitik.repository;

import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Type.categoryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByName(String name);

    Optional<Category> findByDescription(String description);

    List<Category> findByType(categoryType type);

    Optional<Category> findByColor(String color);

    List<Category> findAllByName(String name);

    List<Category> findAllByType(categoryType type);

    List<Category> findAllByColor(String color);

    List<Category> findAllByDescriptionContaining(String description);

    List<Category> findAllByCreatedAt(LocalDateTime createdAt);

    List<Category> findAllByUpdatedAt(LocalDateTime updatedAt);

    Optional<Category> findByCompany_IdAndType(
            Long companyId,
            categoryType type
    );

    List<Category> findAllByCompany_IdOrderByNameAsc(Long companyId);
}
