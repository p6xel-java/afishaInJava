package com.example.afisha.controller;

import com.example.afisha.dto.EventResponseDto;
import com.example.afisha.dto.TicketResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.entity.Ticket;
import com.example.afisha.entity.TicketStatus;
import com.example.afisha.repository.TicketRepository;
import com.example.afisha.service.EventService;
import com.example.afisha.service.TicketService;
import com.example.afisha.service.TicketTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketControllerTest {

    @Mock
    private TicketRepository tickets;
    @Mock
    private TicketTokenService tokens;
    @Mock
    private EventService events;
    @Mock
    private TicketService ticketService;
    @InjectMocks
    private TicketController controller;

    private static final String TOKEN = "a".repeat(43);


    @Test
    void rejectsMalformedTokenBeforeDatabaseAccess() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.getTicket("invalid"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(tickets, tokens, events);
    }

    @Test
    void rejectsUnknownTicket() {
        when(tokens.hash(TOKEN)).thenReturn("hashed");
        when(tickets.findByTicketTokenHash("hashed")).thenReturn(Optional.empty());
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.getTicket(TOKEN));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(events);
    }

    @Test
    void rejectsUnpaidTicket() {
        Ticket ticket = new Ticket();
        ticket.setStatus(TicketStatus.PENDING);
        when(tokens.hash(TOKEN)).thenReturn("hashed");
        when(tickets.findByTicketTokenHash("hashed")).thenReturn(Optional.of(ticket));
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.getTicket(TOKEN));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(events);
    }

    @Test
    void returnsPaidTicketDetails() {
        Event event = new Event(); event.setId(9L);
        Ticket ticket = new Ticket(); ticket.setId(12L); ticket.setEvent(event);
        ticket.setStatus(TicketStatus.PAID);
        Instant paidAt = Instant.parse("2026-01-01T10:00:00Z"); ticket.setPaidAt(paidAt);
        when(tokens.hash(TOKEN)).thenReturn("hashed");
        when(tickets.findByTicketTokenHash("hashed")).thenReturn(Optional.of(ticket));
        EventResponseDto eventDto = mock(EventResponseDto.class);
        when(events.getEventById(9L)).thenReturn(eventDto);
        TicketResponseDto response = controller.getTicket(TOKEN);
        assertEquals(12L, response.getTicketId());
        assertEquals("PAID", response.getStatus());
        assertEquals(paidAt, response.getPaidAt());
        assertSame(eventDto, response.getEvent());
    }

    @Test
    void returnsCurrentUserTickets() {

        UserDetails userDetails = mock(UserDetails.class);
        when(userDetails.getUsername()).thenReturn("user@example.com");
        TicketResponseDto ticket = new TicketResponseDto(12L, "PAID", Instant.parse("2026-11-20T10:00:00Z"), new EventResponseDto());
        when(ticketService.getPurchasedTickets("user@example.com")).thenReturn(List.of(ticket));
        List<TicketResponseDto> response = controller.getMyTickets(userDetails);
        assertEquals(1, response.size());
        assertEquals(12L, response.get(0).getTicketId());
        verify(ticketService).getPurchasedTickets("user@example.com");
    }


    @Test
    void returnsEmptyPurchasedTicketsList() {

        UserDetails userDetails = mock(UserDetails.class);
        when(userDetails.getUsername()).thenReturn("user@example.com");
        when(ticketService.getPurchasedTickets("user@example.com")).thenReturn(List.of());
        assertTrue(controller.getMyTickets(userDetails).isEmpty());
    }


    @Test
    void rejectsUnauthenticatedUser() {

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> controller.getMyTickets(null));
        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verifyNoInteractions(ticketService);
    }

}