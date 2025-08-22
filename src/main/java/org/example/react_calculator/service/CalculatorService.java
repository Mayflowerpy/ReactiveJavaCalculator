package org.example.react_calculator.service;

import org.example.react_calculator.entity.CalculationResult;
import org.example.react_calculator.entity.Config;
import org.example.react_calculator.entity.DisorderedResult;
import org.example.react_calculator.entity.Lang;
import org.example.react_calculator.entity.OrderedResult;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import javax.script.Bindings;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.example.react_calculator.entity.Lang.JS;
import static org.example.react_calculator.entity.Lang.PY;
import static org.example.react_calculator.entity.Lang.UNKNOWN;

@Service
public class CalculatorService {

    private static final Logger LOGGER = Logger.getLogger(CalculatorService.class.getName());
    private final Config config;
    private final ThreadLocal<ScriptEngine> jsEngine;
    private final ThreadLocal<ScriptEngine> pyEngine;

    private final Lang fOneLang;
    private final Lang fTwoLang;

    public CalculatorService(Config config) {
        this.config = config;
        ScriptEngineManager manager = new ScriptEngineManager();
        this.jsEngine = ThreadLocal.withInitial(() -> findEngine(manager, JS.getEngineName()));
        this.pyEngine = ThreadLocal.withInitial(() -> findEngine(manager, PY.getEngineName()));
        this.fOneLang = detectLanguage(config.function1());
        this.fTwoLang = detectLanguage(config.function2());
    }

    private Lang detectLanguage(String code) {
        String trimmed = code == null ? "" : code.trim();
        if (trimmed.startsWith("function")) {
            return JS;
        } else if (trimmed.startsWith("def") || trimmed.startsWith("lambda")) {
            return PY;
        } else {
            return UNKNOWN;
        }
    }

    private ScriptEngine findEngine(ScriptEngineManager manager, String name) {
        ScriptEngine engine = null;
        try {
            engine = manager.getEngineByName(name);
        } catch (Throwable ex) {
            LOGGER.log(Level.INFO, "Не найден Engine: " + name, ex);
        }
        return engine;
    }

    public Flux<String> calculate(int count, boolean ordered) {
        if (ordered) {
            return ordered(count);
        } else {
            return disordered(count);
        }
    }

    public Flux<String> disordered(int count) {
        Flux<String> firstCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .map(i -> (new DisorderedResult(i, 1, exec(config.function1(), i, fOneLang))).toString());
        Flux<String> secondCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .map(i -> (new DisorderedResult(i, 2, exec(config.function2(), i, fTwoLang))).toString());
        return Flux.merge(firstCode, secondCode);
    }

    public Flux<String> ordered(int count) {
        AtomicInteger fOneCounter = new AtomicInteger(count);
        AtomicInteger fTwoCounter = new AtomicInteger(count);
        Flux<CalculationResult> firstCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .doOnNext(i -> fOneCounter.getAndDecrement())
                .map(i -> exec(config.function1(), i, fOneLang));
        Flux<CalculationResult> secondCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .doOnNext(i -> fTwoCounter.getAndDecrement())
                .map(i -> exec(config.function2(), i, fTwoLang));
        return firstCode.zipWith(secondCode, (fOne, fTwo) -> (
                new OrderedResult(
                    fOne, fOneCounter.get(),
                    fTwo, fTwoCounter.get())
                ).toString()
        );
    }

    private CalculationResult exec(String code, Long iter, Lang lang) {
        long start = System.nanoTime();
        try {
            String result = evaluate(code, iter, lang);
            return new CalculationResult(iter, result, System.nanoTime() - start);
        } catch (Exception e) {
            long elapsed = System.nanoTime() - start;
            LOGGER.log(Level.WARNING, "Ошибка исполнения на итерации {0}: {1}", new Object[]{iter, e.toString()});
            return new CalculationResult(iter, "Ошибка исполнения на итерации " + iter + ": " + e.getMessage(), elapsed);
        }
    }

    private String evaluate(String code, long x, Lang lang) throws ScriptException {
        if (code == null || code.trim().isEmpty()) {
            return "0";
        }
        String trimmed = code.trim();

        // JavaScript
        if (lang == JS) {
            ScriptEngine js = jsEngine.get();
            Bindings bindings = js.createBindings();
            bindings.put("x", x);
            Object val = js.eval("var result = " + trimmed + "; result(x);", bindings);
            return String.valueOf(val);
        } else if (lang == PY) {
            // Python
            ScriptEngine py = pyEngine.get();
            Bindings bindings = py.createBindings();
            bindings.put("x", x);
            String pySrc = trimmed + "\nresult = f(x)";
            py.eval(pySrc, bindings);
            return String.valueOf(bindings.get("result"));
        } else {
            throw new IllegalArgumentException("Неизвестный язык: " + lang);
        }
    }
}
