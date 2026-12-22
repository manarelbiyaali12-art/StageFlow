package dev.stageflow.user;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    long countByCreatedAtAfter(Instant since);

    @Query("select u.createdAt from User u where u.createdAt >= :since")
    java.util.List<Instant> createdSince(@Param("since") Instant since);

    @Query("""
            select u from User u
            where (:q is null or lower(u.email) like lower(concat('%', :q, '%')) or lower(u.fullName) like lower(concat('%', :q, '%')))
              and (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
            """)
    Page<User> search(@Param("q") String q, @Param("role") Role role, @Param("status") UserStatus status, Pageable pageable);
}
