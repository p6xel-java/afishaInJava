
package com.example.afisha.config;

import com.example.afisha.service.TimepadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventDataInitializer implements ApplicationRunner {

    private final TimepadService timepadService;

    private String location = "Санкт-Петербург";

    @Value("${afisha.import.target-count}")
    private int targetCount;

    @Override
    public void run(ApplicationArguments args) {

        log.info("Начинаем импорт мероприятий из Timepad");

        try {
            int importedCount = timepadService.importEventsFromTimepad(location, targetCount);

            log.info("Импорт завершён. Добавлено мероприятий: {}", importedCount);

        } catch (Exception e) {
            log.error("Ошибка импорта мероприятий из Timepad", e);
        }
    }
}
