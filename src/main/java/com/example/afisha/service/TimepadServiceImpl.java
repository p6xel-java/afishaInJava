package com.example.afisha.service;

import com.example.afisha.dto.TimepadEventDto;
import com.example.afisha.dto.TimepadResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@Slf4j
@Service
@RequiredArgsConstructor
public class TimepadServiceImpl implements TimepadService {

    private final RestClient timepadClient;

    private final EventRepository eventRepository;

    private static final int PAGE_SIZE = 100;

    private static final int MAX_REQUESTS = 30;

    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private static final DateTimeFormatter TIMEPAD_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXX");

    @Override
    public  int importEventsFromTimepad(String location, int targetCount) {

        if (targetCount <= 0) {
            throw new IllegalArgumentException("Количество мероприятий должно быть положительным");
        }

        int importCount = 0;
        int receivedCount = 0;
        int skippedCount = 0;
        int requestCount = 0;
        int skip = 0;

        String startsAtMin = OffsetDateTime.now(ZONE).withNano(0).toString();

        log.info("Начинаем импорт мероприятий Timepad");
        log.info("Город: {}, необходимо сохранить мероприятий: {}", location, targetCount);

        while (importCount < targetCount && requestCount < MAX_REQUESTS) {

            if (requestCount > 0) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("Импорт мероприятий прерван");
                    break;
                }
            }

            final int currentSkip = skip;
            requestCount++;
            log.info("Запрос №{}: limit={}, skip={}, сохранено {}/{}", requestCount, PAGE_SIZE, currentSkip, importCount, targetCount);
            TimepadResponseDto responseDto;

            try {
                responseDto = timepadClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .path("/events.json")
                                .queryParam("cities", "{city}")
                                .queryParam("limit", PAGE_SIZE)
                                .queryParam("skip", currentSkip)
                                .queryParam("sort", "-created_at")
                                .queryParam(
                                        "starts_at_min",
                                        "{startsAtMin}"
                                )
                                .queryParam(
                                        "fields",
                                        "id,name,description_short,"
                                                + "starts_at,location,"
                                                + "registration_data"
                                )
                                .build(location, startsAtMin))
                        .retrieve()
                        .body(TimepadResponseDto.class);

            } catch (HttpClientErrorException.TooManyRequests e) {
                log.warn("Достигнут лимит запросов Timepad API. " + "Импорт остановлен");
                break;
            }

            if (responseDto == null || responseDto.getValues() == null || responseDto.getValues().isEmpty()) {
                log.info("Доступные мероприятия закончились");

                break;
            }

            int pageEventCount = responseDto.getValues().size();

            receivedCount += pageEventCount;

            for (TimepadEventDto dto : responseDto.getValues()) {
                if (importCount >= targetCount) {
                    break;
                }
                if (saveNewEvent(dto)) {
                    importCount++;

                } else {

                    skippedCount++;
                }
            }

            skip += pageEventCount;

            log.info("Прогресс импорта: {}/{} мероприятий", importCount, targetCount);

            if (pageEventCount < PAGE_SIZE) {
                log.info("Достигнута последняя страница Timepad");

                break;
            }
        }

        log.info("Запрошено мероприятий: {}", targetCount);
        log.info("Выполнено API-запросов: {}", requestCount);
        log.info("Получено мероприятий: {}", receivedCount);
        log.info("Пропущено мероприятий: {}", skippedCount);
        log.info("Сохранено мероприятий: {}", importCount);

        if (importCount < targetCount) {
            log.warn("Не удалось достичь цели импорта: {}/{}", importCount, targetCount);

        } else {
            log.info("Цель импорта успешно достигнута");
        }

        return importCount;
    }




    private boolean saveNewEvent(TimepadEventDto dto) {

        if (dto == null || dto.getId() == null || dto.getName() == null || dto.getName().isBlank() || dto.getStartsAt() == null) {

            log.warn("Мероприятие пропущено: отсутствуют обязательные поля");

            return false;
        }

        String externalId = dto.getId().toString();
        String title = dto.getName().strip();
        String venue = resolveVenue(dto).strip();

        if (eventRepository.existsByExternalId(externalId)) {

            log.info("Мероприятие уже существует: {}", externalId);

            return false;
        }

        if (eventRepository.existsDuplicate(title, venue)) {

            log.info("Дубликат пропущен: title={}, venue={}", title, venue);

            return false;
        }

        LocalDateTime startDateTime;

        try {
            startDateTime = OffsetDateTime.parse(dto.getStartsAt(), TIMEPAD_DATE_FORMAT).atZoneSameInstant(ZONE).toLocalDateTime();

        } catch (DateTimeParseException e) {

            log.warn("Некорректная дата мероприятия: {}", externalId);

            return false;
        }

        if (!startDateTime.isAfter(LocalDateTime.now(ZONE))) {

            return false;
        }

        Event event = new Event();
        event.setExternalId(externalId);
        event.setTitle(title);
        event.setDescription(dto.getDescriptionShort());
        event.setStartDateTime(startDateTime);
        event.setVenue(venue);

        if (dto.getRegistrationData() != null) {
            event.setPrice(dto.getRegistrationData().getPriceMin());
        }

        try {
            eventRepository.saveAndFlush(event);
            log.info("Мероприятие успешно сохранено: {}", title);

            return true;

        } catch (DataIntegrityViolationException e) {
            if (eventRepository.existsByExternalId(externalId) || eventRepository.existsDuplicate(title, venue)) {
                log.info("Дубликат пропущен: {}", title);

                return false;
            }

            throw e;
        }
    }




    private String resolveVenue(TimepadEventDto dto) {

        if (dto.getLocation() == null) {

            log.warn("Отсутствует информация о месте проведения: id={}", dto.getId());

            return "Место уточняется";
        }

        String address = dto.getLocation().getAddress();

        if (address != null && !address.isBlank()) {
            return address;
        }

        String city = dto.getLocation().getCity();

        if (city != null && !city.isBlank()) {
            return city;
        }

        return "Место уточняется";
    }
}