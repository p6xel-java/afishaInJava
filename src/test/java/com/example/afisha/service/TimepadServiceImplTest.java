package com.example.afisha.service;

import com.example.afisha.dto.TimepadEventDto;
import com.example.afisha.dto.TimepadResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TimepadServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXX");

    @Mock
    private RestClient timepadClient;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private RestClient.RequestHeadersUriSpec requestUri;

    @Mock
    private RestClient.RequestHeadersSpec requestHeaders;

    @Mock
    private RestClient.ResponseSpec responseSpec;

    @InjectMocks
    private TimepadServiceImpl service;

    @SuppressWarnings("unchecked")
    private void stubRequest(TimepadResponseDto... responses) {

        when(timepadClient.get()).thenReturn(requestUri);

        when(requestUri.uri(any(Function.class))).thenReturn(requestHeaders);

        when(requestHeaders.retrieve()).thenReturn(responseSpec);

        when(responseSpec.body(TimepadResponseDto.class)).thenReturn(responses[0], java.util.Arrays.copyOfRange(responses, 1, responses.length));
    }

    private void stubSave() {
        when(eventRepository.saveAndFlush(any(Event.class))).thenAnswer(invocation -> {Event event = invocation.getArgument(0);event.setId(1L);return event;});
    }

    private TimepadEventDto exampleEvent(long id, String title, String address, String date, BigDecimal price) {

        TimepadEventDto dto = new TimepadEventDto();
        dto.setId(id);
        dto.setName(title);
        dto.setDescriptionShort("Описание мероприятия");
        dto.setStartsAt(date);
        TimepadEventDto.Location location = dto.new Location();
        location.setCity("Санкт-Петербург");
        location.setAddress(address);
        dto.setLocation(location);
        TimepadEventDto.RegistrationData registrationData = dto.new RegistrationData();
        registrationData.setPriceMin(price);
        dto.setRegistrationData(registrationData);

        return dto;
    }

    private String futureDate(int days) {
        return OffsetDateTime.now(ZONE).plusDays(days).withNano(0).format(FORMAT);
    }

    private TimepadEventDto exampleEvent(long id, String title) {
        return exampleEvent(id, title, "Невский проспект, 10", futureDate(10), new BigDecimal("1000.00"));
    }

    private TimepadResponseDto response(List<TimepadEventDto> values) {

        TimepadResponseDto response = new TimepadResponseDto();
        response.setValues(values);
        response.setTotal(values == null ? 0 : values.size());
        return response;
    }

    @Test
    void importsNewEventAndMapsAllFields() {

        TimepadEventDto dto = exampleEvent(123L, "Концерт");

        stubRequest(response(List.of(dto)));
        stubSave();

        int imported = service.importEventsFromTimepad("Санкт-Петербург", 1);

        assertEquals(1, imported);
        ArgumentCaptor<Event> captor = ArgumentCaptor.forClass(Event.class);

        verify(eventRepository).saveAndFlush(captor.capture());

        Event saved = captor.getValue();

        assertAll(
                () -> assertEquals("123", saved.getExternalId()),
                () -> assertEquals("Концерт", saved.getTitle()),
                () -> assertEquals("Описание мероприятия", saved.getDescription()),
                () -> assertEquals("Невский проспект, 10", saved.getVenue()),
                () -> assertEquals(new BigDecimal("1000.00"), saved.getPrice()),
                () -> assertEquals(OffsetDateTime.parse(dto.getStartsAt(), FORMAT).atZoneSameInstant(ZONE).toLocalDateTime(), saved.getStartDateTime()));
    }



    @Test
    void skipsDuplicateWithDifferentExternalId() {

        TimepadEventDto dto = exampleEvent(456L, "Концерт");

        stubRequest(response(List.of(dto)));

        when(eventRepository.existsDuplicate("Концерт", "Невский проспект, 10")).thenReturn(true);

        int imported = service.importEventsFromTimepad("Санкт-Петербург", 1);

        assertEquals(0, imported);

        verify(eventRepository, never()).saveAndFlush(any(Event.class));
    }

    @Test
    void skipsIdenticalEventsWithDifferentDates() {

        TimepadEventDto first = exampleEvent(1L, "Бесплатная экскурсия", "Санкт-Петербург", futureDate(10), BigDecimal.ZERO);

        TimepadEventDto second = exampleEvent(2L, "Бесплатная экскурсия", "Санкт-Петербург", futureDate(11), BigDecimal.ZERO);

        stubRequest(response(List.of(first, second)));

        when(eventRepository.existsDuplicate("Бесплатная экскурсия", "Санкт-Петербург")).thenReturn(false, true);

        stubSave();

        int imported = service.importEventsFromTimepad("Санкт-Петербург", 2);

        assertEquals(1, imported);

        verify(eventRepository, times(1)).saveAndFlush(any(Event.class));
    }

    @Test
    void importsSameTitleAtDifferentVenues() {

        TimepadEventDto first = exampleEvent(1L, "Концерт", "Площадка 1", futureDate(10), BigDecimal.ZERO);

        TimepadEventDto second = exampleEvent(2L, "Концерт", "Площадка 2", futureDate(10), BigDecimal.ZERO);

        stubRequest(response(List.of(first, second)));
        stubSave();

        assertEquals(2, service.importEventsFromTimepad("Санкт-Петербург", 2));

        verify(eventRepository, times(2)).saveAndFlush(any(Event.class));
    }

    @Test
    void skipsEventWithInvalidDate() {

        TimepadEventDto dto = exampleEvent(123L, "Концерт");

        dto.setStartsAt("invalid-date");

        stubRequest(response(List.of(dto)));

        assertEquals(0, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verify(eventRepository, never()).saveAndFlush(any(Event.class));
    }

    @Test
    void skipsExpiredEvent() {

        TimepadEventDto dto = exampleEvent(123L, "Концерт");

        dto.setStartsAt(OffsetDateTime.now(ZONE).minusDays(1).format(FORMAT));

        stubRequest(response(List.of(dto)));

        assertEquals(0, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verify(eventRepository, never()).saveAndFlush(any(Event.class));
    }

    @Test
    void skipsEventWithoutTitle() {

        TimepadEventDto dto = exampleEvent(123L, " ");

        stubRequest(response(List.of(dto)));

        assertEquals(0, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verifyNoInteractions(eventRepository);
    }

    @Test
    void importsFreeEvent() {

        TimepadEventDto dto = exampleEvent(123L, "Бесплатная экскурсия", "Санкт-Петербург", futureDate(10), BigDecimal.ZERO);

        stubRequest(response(List.of(dto)));
        stubSave();

        assertEquals(1, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verify(eventRepository).saveAndFlush(argThat(event -> event.getPrice() != null && event.getPrice().signum() == 0));
    }

    @Test
    void usesCityWhenAddressIsMissing() {

        TimepadEventDto dto = exampleEvent(123L, "Концерт");

        dto.getLocation().setAddress(null);

        stubRequest(response(List.of(dto)));
        stubSave();

        assertEquals(1, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verify(eventRepository).saveAndFlush(argThat(event -> "Санкт-Петербург".equals(event.getVenue())));
    }

    @Test
    void usesDefaultVenueWhenLocationIsMissing() {

        TimepadEventDto dto = exampleEvent(123L, "Концерт");
        dto.setLocation(null);
        stubRequest(response(List.of(dto)));
        stubSave();
        assertEquals(1, service.importEventsFromTimepad("Санкт-Петербург", 1));

        verify(eventRepository).saveAndFlush(argThat(event -> "Место уточняется".equals(event.getVenue())));
    }

    @Test
    void stopsWhenApiReturnsEmptyList() {

        stubRequest(response(List.of()));

        assertEquals(0, service.importEventsFromTimepad("Санкт-Петербург", 100));
        verify(timepadClient, times(1)).get();
        verifyNoInteractions(eventRepository);
    }

    @Test
    void stopsWhenApiReturnsNull() {

        stubRequest((TimepadResponseDto) null);

        assertEquals(0, service.importEventsFromTimepad("Санкт-Петербург", 100));

        verifyNoInteractions(eventRepository);
    }

    @Test
    void doesNotSaveMoreEventsThanRequested() {

        stubRequest(response(List.of(exampleEvent(1L, "Концерт 1"), exampleEvent(2L, "Концерт 2"), exampleEvent(3L, "Концерт 3"))));

        stubSave();

        assertEquals(2, service.importEventsFromTimepad("Санкт-Петербург", 2));

        verify(eventRepository, times(2)).saveAndFlush(any(Event.class));

        verify(timepadClient, times(1)).get();
    }

    @Test
    void continuesImportUntilTargetIsReached() {

        List<TimepadEventDto> firstPage = new ArrayList<>();

        for (int i = 1; i <= 100; i++) {
            firstPage.add(exampleEvent(i, "Дубликат"));
        }

        List<TimepadEventDto> secondPage = List.of(exampleEvent(101L, "Концерт 1"), exampleEvent(102L, "Концерт 2"));

        stubRequest(response(firstPage), response(secondPage));

        when(eventRepository.existsDuplicate("Дубликат", "Невский проспект, 10")).thenReturn(true);

        stubSave();

        assertEquals(2, service.importEventsFromTimepad("Санкт-Петербург", 2));

        verify(timepadClient, times(2)).get();

        verify(eventRepository, times(2)).saveAndFlush(any(Event.class));
    }

    @Test
    void rejectsZeroTargetCount() {
        assertThrows(IllegalArgumentException.class, () -> service.importEventsFromTimepad("Санкт-Петербург", 0));

        verifyNoInteractions(timepadClient, eventRepository);
    }

    @Test
    void rejectsNegativeTargetCount() {

        assertThrows(IllegalArgumentException.class, () -> service.importEventsFromTimepad("Санкт-Петербург", -10));

        verifyNoInteractions(timepadClient, eventRepository);
    }
}
