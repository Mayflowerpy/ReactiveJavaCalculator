package org.example.react_calculator.service;

import org.example.react_calculator.entity.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import reactor.test.StepVerifier;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Набор модульных тестов для CalculatorService.
 * Особенности:
 * Мокаем Config при помощи Mockito.
 * Проверка в упрощенном виде — по количеству элементов.
 */
@ExtendWith(MockitoExtension.class)
@TestInstance(Lifecycle.PER_CLASS)
class CalculatorServiceTest {

    @Mock
    private Config cfg;

    private CalculatorService service;

    @BeforeEach
    void setUp() {
        // Базовые функции и интервал по умолчанию(lenient)
        Mockito.lenient().when(cfg.function1()).thenReturn("function f(x) { return x * x; }");
        Mockito.lenient().when(cfg.function2()).thenReturn("def f(x):\n    return 10 + x");
        Mockito.lenient().when(cfg.interval()).thenReturn(10); // мс
        service = new CalculatorService(cfg);
    }

    /**
     * Упорядоченный режим должен отдать ровно count строк.
     */
    @Test
    void orderedSuccessCalculationTest() {
        int count = 10;
        int interval = 10;
        Mockito.when(cfg.interval())
                .thenReturn(interval);

        StepVerifier.withVirtualTime(() -> service.calculate(count, true))
                .thenAwait(Duration.ofMillis((long) interval * count + 200))
                .expectNextCount(count)
                .expectComplete()
                .verify();
    }

    /**
     * Неупорядоченный режим должен отдать ровно 2*count строк (по одной на каждую функцию).
     */
    @Test
    void disorderedSuccessCalculationTest() {
        int count = 10;
        int interval = 10;
        Mockito.when(cfg.interval())
                .thenReturn(interval);

        StepVerifier.withVirtualTime(() -> service.disordered(count))
                .thenAwait(Duration.ofMillis((long) interval * count + 200))
                .expectNextCount(2L * count)
                .expectComplete()
                .verify();
    }

    /**
     * Ошибочная JS-функция должна отражаться в тексте результатов как сообщение об ошибке.
     * Создаем локальный мок Config со сломанной JS-функцией непосредственно в supplier,
     * чтобы виртуальное время корректно управляло источником interval.
     */
    @Test
    @Timeout(10)
    void disorderedErrorJsFunctionTest() {
        int count = 3;
        int interval = 10;

        StepVerifier.withVirtualTime(() -> {
                    Config errorMockConf = Mockito.mock(Config.class);
                    Mockito.when(errorMockConf.function1()).thenReturn("function f(x) { return y + 1; }"); // y не определена
                    Mockito.when(errorMockConf.function2()).thenReturn("def f(x):\n    return 10 + x");
                    Mockito.when(errorMockConf.interval()).thenReturn(interval);
                    CalculatorService mockService = new CalculatorService(errorMockConf);
                    return mockService.disordered(count).take(2L * count).collectList();
                })
                .thenAwait(Duration.ofMillis((long) interval * count + 200))
                .assertNext(list -> {
                    assertEquals(2 * count, list.size(), "Неверное число элементов");
                    boolean hasError = list.stream().anyMatch(s -> s.contains("Ошибка исполнения"));
                    assertTrue(hasError, "Не найдено сообщение об ошибке в результатах: " + list);
                })
                .verifyComplete();
    }
}
