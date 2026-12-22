package dev.stageflow.favorite;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    @EntityGraph(attributePaths = {"offer", "offer.company", "offer.category"})
    List<Favorite> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    Optional<Favorite> findByStudentIdAndOfferId(Long studentId, Long offerId);

    boolean existsByStudentIdAndOfferId(Long studentId, Long offerId);

    @Query("select f.offer.id from Favorite f where f.student.id = :studentId")
    List<Long> findOfferIds(@Param("studentId") Long studentId);

    @EntityGraph(attributePaths = {"offer", "student", "student.user"})
    @Query("select f from Favorite f where f.offer.status = 'PUBLISHED' and f.offer.deadline between :from and :to")
    List<Favorite> findExpiringBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
