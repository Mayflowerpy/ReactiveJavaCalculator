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

/**
 * Сервис калькулятора.
 * Выполняет пользовательские функции на JavaScript (Nashorn) и Python (Jython)
 * и возвращает результаты вычислений реактивными потоками (Flux).
 * Поддерживает упорядоченный и неупорядоченный режимы вывода результатов.
 */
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

    /**
     * Определяет язык исходного кода пользовательской функции.
     *
     * @param code исходный код функции
     * @return Lang: JS, PY или UNKNOWN
     */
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

    /**
     * Находит и возвращает Engine другого языка по имени.
     * В случае отсутствия движка пишет в лог и возвращает null.
     *
     * @param manager менеджер скриптов
     * @param name    имя движка (например, "nashorn" или "python")
     * @return ScriptEngine или null
     */
    private ScriptEngine findEngine(ScriptEngineManager manager, String name) {
        ScriptEngine engine = null;
        try {
            engine = manager.getEngineByName(name);
        } catch (Throwable ex) {
            LOGGER.log(Level.INFO, "Не найден Engine: " + name, ex);
        }
        return engine;
    }

    /**
     * Запускает вычисления в упорядоченном или неупорядоченном режиме.
     *
     * @param count   количество итераций на каждую функцию
     * @param ordered true — упорядоченный вывод, false — неупорядоченный
     * @return поток строк
     */
    public Flux<String> calculate(int count, boolean ordered) {
        if (ordered) {
            return ordered(count);
        } else {
            return disordered(count);
        }
    }

    /**
     * Неупорядоченный (асинхронный) вывод: каждая строка — результат одной функции,
     * отправляемый по мере готовности, независимо от другой функции.
     * Формат строки: <номер итерации>, <номер функции>, <результат>, <время>.
     *
     * @param count количество итераций на каждую функцию
     * @return поток строковых результатов без гарантии порядка между функциями
     */
    public Flux<String> disordered(int count) {
        Flux<String> firstCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .map(i -> (new DisorderedResult(i, 1, exec(config.function1(), i, fOneLang))).toString());
        Flux<String> secondCode = Flux.interval(Duration.ofMillis(config.interval()))
                .take(count)
                .map(i -> (new DisorderedResult(i, 2, exec(config.function2(), i, fTwoLang))).toString());
        return Flux.merge(firstCode, secondCode);
    }

    /**
     * При упорядоченном выводе результаты обеих функций группируются по итерациям: вывод на клиент
     * происходит только тогда, когда завершены оба вычисления (функции 1 и функции 2) для текущей итерации.
     * Формат строки: <№ итерации>, <рез. функции 1>, <время 1>, <бф. функции 1>, <рез. функции 2>, <время 2>, <бф. функции 2>.
     *
     * @param count количество итераций на каждую функцию
     * @return поток строковых результатов, упорядоченных по итерациям
     */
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

    /**
     * Выполняет пользовательскую функцию на заданной итерации и возвращает
     * результат вместе со временем вычисления.
     * В случае исключения — пишет предупреждение в лог и возвращает текст ошибки в результате.
     *
     * @param code исходный код функции
     * @param iter номер итерации
     * @param lang язык выполнения
     * @return результат вычисления с номером итерации и временем
     */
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

    /**
     * Исполняет код функции в соответствующем движком и возвращает результат.
     * Ожидается, что код описывает функцию вида:
     *  - для JS: function f(x) { ... }
     *  - для Python: def f(x): ...
     *
     * @param code исходный код функции
     * @param x    аргумент функции
     * @param lang язык выполнения
     * @return строковое представление результата вычисления
     * @throws ScriptException при ошибках исполнения скрипта
     */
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
