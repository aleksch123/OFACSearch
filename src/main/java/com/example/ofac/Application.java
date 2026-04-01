package com.example.ofac;

import com.example.ofac.config.WebDriverConfig;
import com.example.ofac.exception.ApplicationException;
import com.example.ofac.model.SanctionRecord;
import com.example.ofac.service.CsvReaderService;
import com.example.ofac.service.ResultWriterService;
import com.example.ofac.service.SearchService;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Scanner;

@Slf4j
public class Application {

    private static final String BASE_URL = "https://sanctionssearch.ofac.treas.gov";

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in, "UTF-8");

        try {
            // Вывод информации о приложении
            System.out.println("========================================");
            System.out.println("OFAC Sanctions Search Tool");
            System.out.println("========================================");
            System.out.println();

            // Запрос пути к CSV файлу
            System.out.print("Введите путь к CSV файлу: ");
            String filePath = scanner.nextLine().trim();

            // Проверка наличия файла
            Path path = Paths.get(filePath);
            if (!Files.exists(path)) {
                System.err.println("Ошибка: Файл не найден по пути: " + filePath);
                System.exit(1);
            }

            log.info("Найден файл: {}", filePath);

            // Чтение CSV файла с правильной кодировкой
            CsvReaderService readerService = new CsvReaderService();
            List<SanctionRecord> records = readerService.readRecords(filePath, StandardCharsets.UTF_8);
            log.info("Загружено записей: {}", records.size());

            if (records.isEmpty()) {
                log.warn("CSV файл не содержит данных для обработки");
                System.exit(0);
            }

            // Вывод первых нескольких записей для проверки
            System.out.println("\nПервые 3 записи из файла:");
            for (int i = 0; i < Math.min(3, records.size()); i++) {
                SanctionRecord record = records.get(i);
                System.out.printf("  %d. Name: %s, Tax ID: %s%n",
                        i + 1, record.getOriginalName(), record.getTaxId());
            }
            System.out.println();

            // Настройка WebDriver
            configureWebDriverFromEnv();

            // Выполнение поиска
            System.out.println("Начинаю поиск...");
            SearchService searchService = createSearchService();
            List<SanctionRecord> results = searchService.searchRecords(records, BASE_URL);

            // Сохранение результатов
            String outputPath = generateOutputPath(filePath);
            ResultWriterService writerService = new ResultWriterService();
            writerService.writeResults(results, outputPath, StandardCharsets.UTF_8);

            // Подсчет статистики
            long foundCount = results.stream()
                    .filter(r -> r.getLink() != null && !r.getLink().isEmpty()
                            && !r.getLink().equals("Данные не обнаружены")
                            && !r.getLink().contains("Ошибка"))
                    .count();

            System.out.println("\n========================================");
            System.out.printf("Обработка завершена!%n");
            System.out.printf("Всего записей: %d%n", results.size());
            System.out.printf("Найдено ссылок: %d%n", foundCount);
            System.out.printf("Не найдено: %d%n", results.size() - foundCount);
            System.out.printf("Результаты сохранены в: %s%n", outputPath);
            System.out.println("========================================");

        } catch (ApplicationException e) {
            System.err.println("Ошибка: " + e.getMessage());
            log.error("Ошибка приложения: {}", e.getMessage(), e);
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Непредвиденная ошибка: " + e.getMessage());
            log.error("Непредвиденная ошибка: {}", e.getMessage(), e);
            System.exit(1);
        } finally {
            scanner.close();
        }
    }

    private static void configureWebDriverFromEnv() {
        String browser = System.getenv("OFAC_BROWSER");
        String headlessEnv = System.getenv("OFAC_HEADLESS");
        String timeoutEnv = System.getenv("OFAC_TIMEOUT");
        String browserSize = System.getenv("OFAC_BROWSER_SIZE");

        if (browser != null || headlessEnv != null || timeoutEnv != null || browserSize != null) {
            boolean headless = Boolean.parseBoolean(headlessEnv);
            long timeout = timeoutEnv != null ? Long.parseLong(timeoutEnv) : 10000;
            String finalBrowser = browser != null ? browser : "chrome";
            String finalSize = browserSize != null ? browserSize : "1920x1080";

            WebDriverConfig.init(finalBrowser, headless, timeout, finalSize);
        } else {
            WebDriverConfig.init();
        }
    }

    private static SearchService createSearchService() {
        String headlessFlag = System.getProperty("headless");

        if (headlessFlag != null) {
            boolean headless = Boolean.parseBoolean(headlessFlag);
            log.info("Запуск в безголовом режиме: {}", headless);
            return new SearchService(headless);
        }

        return new SearchService();
    }

    private static String generateOutputPath(String inputPath) {
        Path path = Paths.get(inputPath);
        String fileName = path.getFileName().toString();
        String nameWithoutExt = fileName.contains(".")
                ? fileName.substring(0, fileName.lastIndexOf('.'))
                : fileName;

        Path parent = path.getParent();
        if (parent == null) {
            return nameWithoutExt + "_results.csv";
        }

        return parent.resolve(nameWithoutExt + "_results.csv").toString();
    }
}