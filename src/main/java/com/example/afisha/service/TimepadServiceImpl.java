package com.example.afisha.service;

import com.example.afisha.dto.TimepadEventDto;
import com.example.afisha.dto.TimepadResponseDto;
import com.example.afisha.entity.Event;
import com.example.afisha.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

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

    private static final int PAGE_SIZE = 20;

    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    private static final DateTimeFormatter TIMEPAD_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXX");

    @Override
    public int importEventsFromTimepad(String location, int pageCount) {

        int importCount = 0;
        int receivedCount = 0;
        int skippedCount = 0;

        String startsAtMin = OffsetDateTime.now(ZONE).withNano(0).toString();

        log.info("Начинаем импорт мероприятий Timepad");
        log.info("Параметры импорта: city={}, pages={}, " + "pageSize={}, startsAtMin={}", location, pageCount, PAGE_SIZE, startsAtMin);

        for (int page = 0; page < pageCount; page++) {
            int skip = page * PAGE_SIZE;

            log.info("Запрашиваем страницу {}/{}: limit={}, skip={}", page + 1, pageCount, PAGE_SIZE, skip);

            TimepadResponseDto responseDto = timepadClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/events.json")
                            .queryParam("cities", "{city}")
                            .queryParam("limit", PAGE_SIZE)
                            .queryParam("skip", skip)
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

            if (responseDto == null) {

                log.warn("Timepad вернул пустой ответ");

                break;
            }

            log.info("Общее количество мероприятий Timepad: {}", responseDto.getTotal());

            if (responseDto.getValues() == null) {

                log.warn("В ответе Timepad отсутствует поле values");

                break;
            }

            if (responseDto.getValues().isEmpty()) {

                log.warn("Timepad вернул пустой список мероприятий");

                break;
            }

            int pageEventCount = responseDto.getValues().size();
            receivedCount += pageEventCount;

            log.info("Получено мероприятий на странице {}: {}", page + 1, pageEventCount);

            for (TimepadEventDto dto : responseDto.getValues()) {

                if (saveNewEvent(dto)) {
                    importCount++;
                } else {
                    skippedCount++;
                }
            }

            if (pageEventCount < PAGE_SIZE) {
                log.info("Достигнута последняя страница Timepad");
                break;
            }
        }


        log.info("Получено мероприятий: {}", receivedCount);
        log.info("Пропущено мероприятий: {}", skippedCount);
        log.info("Сохранено мероприятий: {}", importCount);


        return importCount;
    }


    private boolean saveNewEvent(TimepadEventDto dto) {

        if (dto == null) {
            log.warn("Получено пустое мероприятие");
            return false;
        }

        log.info("Обрабатываем мероприятие: id={}, name={}, startsAt={}", dto.getId(), dto.getName(), dto.getStartsAt());


        if (dto.getId() == null || dto.getName() == null || dto.getName().isBlank() || dto.getStartsAt() == null) {

            log.warn("Мероприятие пропущено: отсутствуют обязательные поля. " + "id={}, name={}, startsAt={}", dto.getId(), dto.getName(), dto.getStartsAt());

            return false;
        }

        String externalId = "timepad:" + dto.getId();


        if (eventRepository.existsByExternalId(externalId)) {

            log.info("Мероприятие уже существует в БД: {}", externalId);

            return false;
        }



        LocalDateTime startDateTime;

        try {

            startDateTime = OffsetDateTime.parse(dto.getStartsAt(), TIMEPAD_DATE_FORMAT).atZoneSameInstant(ZONE).toLocalDateTime();

        } catch (DateTimeParseException e) {

            log.warn("Мероприятие пропущено: некорректная дата. " + "id={}, startsAt={}", externalId, dto.getStartsAt());

            return false;
        }



        if (!startDateTime.isAfter(LocalDateTime.now(ZONE))) {

            log.info("Мероприятие уже прошло: id={}, date={}", externalId, startDateTime);

            return false;
        }



        Event event = new Event();
        event.setExternalId(externalId);
        event.setTitle(dto.getName());
        event.setDescription(dto.getDescriptionShort());
        event.setStartDateTime(startDateTime);
        event.setVenue(resolveVenue(dto));



        if (dto.getRegistrationData() != null) {

            event.setPrice(dto.getRegistrationData().getPriceMin());

        } else {

            log.warn("Отсутствует информация о стоимости: id={}", externalId);
        }


        log.info("Сохраняем мероприятие: externalId={}, " + "title={}, venue={}, date={}, price={}", event.getExternalId(), event.getTitle(), event.getVenue(), event.getStartDateTime(), event.getPrice());
        Event savedEvent = eventRepository.save(event);
        log.info("Мероприятие успешно сохранено: id={}, externalId={}", savedEvent.getId(), savedEvent.getExternalId());

        return true;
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