package com.example.afisha.service;

import com.example.afisha.dto.TicketResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.entity.Ticket;
import com.example.afisha.entity.TicketStatus;
import com.example.afisha.repository.TicketRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    private static final String EMAIL = "user@example.com";

    @Mock
    private TicketRepository ticketRepository;

    @InjectMocks
    private TicketService ticketService;

    @Test
    void returnsPurchasedTickets() {

        Ticket ticket = createTicket(12L, Instant.parse("2026-11-20T10:00:00Z"));
        when(ticketRepository.findAllByUserEmailAndStatus(EMAIL, TicketStatus.PAID)).thenReturn(List.of(ticket));

        List<TicketResponseDto> result = ticketService.getPurchasedTickets(EMAIL);
        assertEquals(1, result.size());
        TicketResponseDto dto = result.get(0);

        assertAll(
                () -> assertEquals(12L, dto.getTicketId()),
                () -> assertEquals("PAID", dto.getStatus()),
                () -> assertEquals(ticket.getPaidAt(), dto.getPaidAt()),
                () -> assertEquals(5L, dto.getEvent().getId()),
                () -> assertEquals("Концерт", dto.getEvent().getTitle()),
                () -> assertEquals(new BigDecimal("1500.00"), dto.getEvent().getPrice()));

        verify(ticketRepository).findAllByUserEmailAndStatus(EMAIL, TicketStatus.PAID);
    }

    @Test
    void returnsEmptyListWhenUserHasNoTickets() {

        when(ticketRepository.findAllByUserEmailAndStatus(EMAIL, TicketStatus.PAID)).thenReturn(List.of());
        List<TicketResponseDto> result = ticketService.getPurchasedTickets(EMAIL);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void preservesRepositorySorting() {

        Ticket newest = createTicket(12L, Instant.parse("2026-11-20T10:00:00Z"));
        Ticket oldest = createTicket(10L, Instant.parse("2026-11-15T10:00:00Z"));
        when(ticketRepository.findAllByUserEmailAndStatus(EMAIL, TicketStatus.PAID)).thenReturn(List.of(newest, oldest));
        List<TicketResponseDto> result = ticketService.getPurchasedTickets(EMAIL);
        assertEquals(List.of(12L, 10L), result.stream().map(TicketResponseDto::getTicketId).toList());
    }

    private Ticket createTicket(Long id, Instant paidAt) {

        Event event = new Event();
        event.setId(5L);
        event.setTitle("Концерт");
        event.setDescription("Музыкальное мероприятие");
        event.setVenue("Санкт-Петербург");
        event.setPrice(new BigDecimal("1500.00"));
        event.setStartDateTime(LocalDateTime.of(2026, 12, 15, 19, 30));
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setEvent(event);
        ticket.setStatus(TicketStatus.PAID);
        ticket.setPaidAt(paidAt);
        return ticket;
    }
}