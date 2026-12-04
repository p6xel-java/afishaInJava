package com.example.afisha.repository;

import com.example.afisha.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {

    boolean existsByExternalId(String externalId);

    @Query("""
            SELECT COUNT(e) > 0
            FROM Event e
            WHERE LOWER(TRIM(e.title)) = LOWER(TRIM(:title))
              AND LOWER(TRIM(e.venue)) = LOWER(TRIM(:venue))
            """)
    boolean existsDuplicate(@Param("title") String title, @Param("venue") String venue);

    List<Event> findByStartDateTimeGreaterThanEqualOrderByStartDateTimeDesc(LocalDateTime now);

    @Modifying
    @Transactional
    @Query("""
        DELETE FROM Event e
        WHERE e.startDateTime < :now
        AND NOT EXISTS (
            SELECT t.id FROM Ticket t
            WHERE t.event = e
        )
        """)
    int deleteExpiredEvents(@Param("now") LocalDateTime now);

}
