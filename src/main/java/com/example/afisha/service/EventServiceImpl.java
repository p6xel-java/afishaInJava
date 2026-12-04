package com.example.afisha.service;

import com.example.afisha.dto.EventRequestDto;
import com.example.afisha.dto.EventResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.exception.EventNotFoundException;
import com.example.afisha.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;

    private final TimepadService timepadService;

    private String location = "Санкт-Петербург";

    @Value("${afisha.import.target-count}")
    private int targetCount;

    @Override
    public void syncEvents() {
        timepadService.importEventsFromTimepad(location, targetCount);
    }

    @Override
    public List<EventResponseDto> getAllEvents() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Moscow"));
        return eventRepository.findByStartDateTimeGreaterThanEqualOrderByStartDateTimeDesc(now).stream()
                .map(this::mapToResponseDto).toList();
    }

    @Override
    public EventResponseDto getEventById(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new EventNotFoundException("Событие с " + id + " не найдено"));
        return mapToResponseDto(event);
    }

    @Override
    public EventResponseDto createEvent(EventRequestDto requestDto) {
        Event event = new Event();
        event.setTitle(requestDto.getTitle());
        event.setDescription(requestDto.getDescription());
        event.setVenue(requestDto.getVenue());
        event.setPrice(requestDto.getPrice());
        event.setStartDateTime(requestDto.getStartDateTime());

        Event savedEvent = eventRepository.save(event);
        return mapToResponseDto(savedEvent);

    }

    private EventResponseDto mapToResponseDto(Event event) {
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
        return value == null
                ? null
                : HtmlUtils.htmlUnescape(value);
    }
}
