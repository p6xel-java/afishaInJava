package com.example.afisha.repository;

import com.example.afisha.entity.Ticket;
import com.example.afisha.entity.TicketStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByTicketTokenHash(String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.id=:id")
    Optional<Ticket> findWithLockById(@Param("id") Long id);


    @Query("select t from Ticket t join fetch t.event where t.user.email = :email and t.status = :status order by t.paidAt desc, t.id desc")
    List<Ticket> findAllByUserEmailAndStatus(@Param("email") String email, @Param("status") TicketStatus status);

}
