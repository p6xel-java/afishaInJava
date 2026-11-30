package com.example.afisha.service;

import com.example.afisha.dto.EventResponseDto;
import com.example.afisha.dto.TicketResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.entity.Ticket;
import com.example.afisha.entity.TicketStatus;
import com.example.afisha.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;

    @Transactional(readOnly = true)
    public List<TicketResponseDto> getPurchasedTickets(String email) {
        return ticketRepository.findAllByUserEmailAndStatus(email, TicketStatus.PAID).stream().map(this::mapToResponceDto).toList();
    }


    private TicketResponseDto mapToResponceDto(Ticket ticket) {
        return new TicketResponseDto(ticket.getId(), ticket.getStatus().name(), ticket.getPaidAt(), mapEvent(ticket.getEvent()));
    }

    private EventResponseDto mapEvent(Event event) {

        EventResponseDto dto = new EventResponseDto();
        dto.setId(event.getId());
        dto.setExternalId(event.getExternalId());
        dto.setTitle(decodeHtml(event.getTitle()));
        dto.setDescription(event.getDescription());
        dto.setVenue(decodeHtml(event.getVenue()));
        dto.setPrice(event.getPrice());
        dto.setStartDateTime(event.getStartDateTime());
        return dto;
    }

    private String decodeHtml(String value) {
        return value == null ? null : HtmlUtils.htmlUnescape(value);
    }


}
