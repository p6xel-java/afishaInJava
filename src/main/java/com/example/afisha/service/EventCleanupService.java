package com.example.afisha.service;

import com.example.afisha.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventCleanupService {

    private final EventRepository eventRepository;

    private static final ZoneId ZONE = ZoneId.of("Europe/Moscow");

    @Scheduled(cron = "0 */5 * * * * ", zone = "Europe/Moscow")
    public void deleteExpiredEvents() {
        LocalDateTime now = LocalDateTime.now(ZONE);
        int countDeleteEvents = eventRepository.deleteExpiredEvents(now);
        if (countDeleteEvents > 0) {
            log.info("Удалено прощедших мероприятий: {}", countDeleteEvents);
        }
    }

}
