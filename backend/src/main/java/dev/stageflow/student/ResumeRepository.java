package dev.stageflow.student;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResumeRepository extends JpaRepository<Resume, Long> {

    List<Resume> findByProfileIdOrderByUploadedAtDesc(Long profileId);

    Optional<Resume> findByIdAndProfileId(Long id, Long profileId);

    long countByProfileId(Long profileId);

    @Query("select r.id from Resume r where r.textStatus is null order by r.id")
    List<Long> findIdsWithoutTextStatus(Pageable pageable);

    /** Text of the student's most recent readable resume (Smart Match 2.0). Only the text column is read. */
    @Query("select r.extractedText from Resume r where r.profile.id = :profileId and r.textStatus = dev.stageflow.student.Resume.TextStatus.EXTRACTED "
            + "order by r.uploadedAt desc, r.id desc")
    List<String> latestExtractedText(@Param("profileId") Long profileId, Pageable pageable);
}
