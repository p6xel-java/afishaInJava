
package com.example.afisha.config;

import com.example.afisha.service.TimepadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventDataInitializerTest {

    @Mock
    private TimepadService timepadService;

    @Mock
    private ApplicationArguments arguments;

    @InjectMocks
    private EventDataInitializer initializer;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(initializer, "targetCount", 100);
    }

    @Test
    void importsEventsOnApplicationStartup() {

        when(timepadService.importEventsFromTimepad("Санкт-Петербург", 100)).thenReturn(100);

        initializer.run(arguments);

        verify(timepadService).importEventsFromTimepad("Санкт-Петербург", 100);
    }

    @Test
    void doesNotThrowWhenImportFails() {

        when(timepadService.importEventsFromTimepad("Санкт-Петербург", 100)).thenThrow(new RuntimeException("Timepad API unavailable"));

        assertDoesNotThrow(() -> initializer.run(arguments));

        verify(timepadService).importEventsFromTimepad("Санкт-Петербург", 100);
    }

    @Test
    void handlesPartialImport() {

        when(timepadService.importEventsFromTimepad("Санкт-Петербург", 100)).thenReturn(23);

        assertDoesNotThrow(() -> initializer.run(arguments));

        verify(timepadService, times(1)).importEventsFromTimepad("Санкт-Петербург", 100);
    }

    @Test
    void usesConfiguredTargetCount() {

        ReflectionTestUtils.setField(initializer, "targetCount", 200);

        initializer.run(arguments);

        verify(timepadService).importEventsFromTimepad("Санкт-Петербург", 200);
    }
}
