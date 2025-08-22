package org.example.react_calculator.controller;

import org.example.react_calculator.service.CalculatorService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api")
public class CalculatorController {

    private final CalculatorService calculatorService;

    public CalculatorController(CalculatorService calculatorService) {
        this.calculatorService = calculatorService;
    }

    /**
     * Запускает вычисления в упорядоченном или неупорядоченном режиме.
     *
     * @param count   количество итераций на каждую функцию
     * @param ordered true — упорядоченный вывод, false — неупорядоченный
     * @return поток строк
     */
    @GetMapping(value = "/calculate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> calculate(@RequestParam int count,
                                  @RequestParam(defaultValue = "true") boolean ordered) {
        return calculatorService.calculate(count, ordered)
                .onErrorResume(throwable -> Mono.just(throwable.getMessage()));
    }
}
