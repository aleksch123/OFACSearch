package com.example;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;
import org.openqa.selenium.By;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static com.codeborne.selenide.Selenide.*;

public class OFACSearch {

    private static final String URL = "https://sanctionssearch.ofac.treas.gov/";
    private static final String SEARCH_INPUT_XPATH = "//*[@id=\"ctl00_MainContent_txtID\"]";
    private static final String SEARCH_BUTTON_XPATH = "//*[@id=\"ctl00_MainContent_btnSearch\"]";
    private static final String INPUT_FILE = "src/main/resources/taxId.csv";
    private static final String OUTPUT_FILE = "src/main/resources/output.csv";

    public static void main(String[] args) {
        configureSelenide();

        List<String> taxIds = readTaxIdsFromFile();

        if (taxIds.isEmpty()) {
            System.err.println("Не найдено ID для обработки в файле: " + INPUT_FILE);
            return;
        }

        System.out.println("Найдено ID для обработки: " + taxIds.size());

        List<SearchResult> allResults = new ArrayList<>();

        try {
            open(URL);

            for (int i = 0; i < taxIds.size(); i++) {
                String taxId = taxIds.get(i);
                System.out.println("\nОбработка " + (i + 1) + "/" + taxIds.size() + ": " + taxId);

                try {
                    List<SearchResult> results = performSearchWithMultipleResults(taxId);
                    allResults.addAll(results);
                    System.out.println("  Найдено результатов: " + results.size());

                    Thread.sleep(1000);

                } catch (Exception e) {
                    System.err.println("  Ошибка при обработке ID " + taxId + ": " + e.getMessage());
                    allResults.add(new SearchResult(taxId));
                }
            }

            writeResultsToFile(allResults);

            System.out.println("\n=== Обработка завершена ===");
            System.out.println("Всего записей: " + allResults.size());
            System.out.println("Результаты сохранены в: " + OUTPUT_FILE);

        } catch (Exception e) {
            System.err.println("Критическая ошибка: " + e.getMessage());
            e.printStackTrace();
        } finally {
            Selenide.closeWebDriver();
        }
    }

    private static List<SearchResult> performSearchWithMultipleResults(String taxId) {
        List<SearchResult> results = new ArrayList<>();

        try {
            // Очищаем и заполняем поле поиска
            $(By.xpath(SEARCH_INPUT_XPATH)).clear();
            $(By.xpath(SEARCH_INPUT_XPATH)).setValue(taxId);
            $(By.xpath(SEARCH_BUTTON_XPATH)).click();

            Thread.sleep(1500);

            // Получаем все строки результатов
            ElementsCollection rows = $$(By.xpath("//*[@id=\"gvSearchResults\"]/tbody/tr"));

            if (rows.isEmpty()) {
                // Нет результатов
                results.add(new SearchResult(taxId, "", "", "", "", "", "" ));
            } else {
                for (int i = 0; i < rows.size(); i++) {
                    // Получаем значения из всех нужных колонок
                    String nameRaw = getColumnValue(i + 1, 1);
                    String address = getColumnValue(i + 1, 2);
                    String type = getColumnValue(i + 1, 3);
                    String program = getColumnValue(i + 1, 4);
                    String list = getColumnValue(i + 1, 5);
                    String score = getColumnValue(i + 1, 6);

                    // Очищаем поле Name от запятых
                    String name = cleanNameField(nameRaw);

                    results.add(new SearchResult(taxId, name, address, type, program, list, score ));
                }
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            results.add(new SearchResult(taxId));
        } catch (Exception e) {
            results.add(new SearchResult(taxId));
        }

        return results;
    }

    private static String cleanNameField(String name) {
        if (name == null || name.isEmpty()) {
            return name != null ? name : "";
        }
        // Удаляем все запятые из строки
        return name.replace(",", "");
    }

    private static String getColumnValue(int rowIndex, int columnIndex) {
        try {
            String xpath = String.format("//*[@id=\"gvSearchResults\"]/tbody/tr[%d]/td[%d]", rowIndex, columnIndex);
            SelenideElement element = $(By.xpath(xpath));

            if (element.exists()) {
                String text = element.getText().trim();
                // Если текст пустой или содержит только пробелы, возвращаем пустую строку
                return text.isEmpty() ? "" : text;
            }
            return "";
        } catch (Exception e) {
            return "";
        }
    }

    private static List<String> readTaxIdsFromFile() {
        List<String> taxIds = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(Paths.get(INPUT_FILE));
             CSVReader csvReader = new CSVReader(reader)) {

            List<String[]> records = csvReader.readAll();

            for (int i = 0; i < records.size(); i++) {
                String[] record = records.get(i);
                if (record.length > 0) {
                    String value = record[0].trim();
                    if (i == 0 && ("tax_id".equalsIgnoreCase(value) || "id".equalsIgnoreCase(value))) {
                        continue;
                    }
                    if (!value.isEmpty()) {
                        taxIds.add(value);
                    }
                }
            }

        } catch (IOException | CsvException e) {
            System.err.println("Ошибка при чтении файла: " + e.getMessage());
        }

        return taxIds;
    }

    private static void writeResultsToFile(List<SearchResult> results) {
        try (Writer writer = Files.newBufferedWriter(Paths.get(OUTPUT_FILE));
             CSVWriter csvWriter = new CSVWriter(writer,
                     CSVWriter.DEFAULT_SEPARATOR,
                     CSVWriter.NO_QUOTE_CHARACTER,
                     CSVWriter.DEFAULT_ESCAPE_CHARACTER,
                     CSVWriter.DEFAULT_LINE_END)) {

            // Заголовки в указанном порядке
            String[] header = {"Tax ID","Name", "Address", "Type", "Program", "List", "Score"};
            csvWriter.writeNext(header);

            for (SearchResult result : results) {
                String[] row = {
                        result.taxId,
                        result.name != null ? result.name : "",
                        result.address != null ? result.address : "",
                        result.type != null ? result.type : "",
                        result.program != null ? result.program : "",
                        result.list != null ? result.list : "",
                        result.score != null ? result.score : ""

                };
                csvWriter.writeNext(row);
            }

            System.out.println("\nРезультаты сохранены в: " + OUTPUT_FILE);
            System.out.println("Всего записей в файле: " + results.size());

        } catch (IOException e) {
            System.err.println("Ошибка при записи в файл: " + e.getMessage());
        }
    }

    private static void configureSelenide() {
        Configuration.browser = "chrome";
        Configuration.headless = false;
        Configuration.timeout = 10000;
        Configuration.browserSize = "1920x1080";
        Configuration.pageLoadTimeout = 30000;
        Configuration.pollingInterval = 500;
    }

    static class SearchResult {
        String taxId;
        String name;
        String address;
        String type;
        String program;
        String list;
        String score;
        String status;
        int rowNumber;
        String errorMessage;

        // Конструктор для успешного результата
        public SearchResult(String taxId, String name, String address, String type,
                            String program, String list, String score) {
            this.taxId = taxId;
            this.name = name;
            this.address = address;
            this.type = type;
            this.program = program;
            this.list = list;
            this.score = score;


        }

        // Конструктор для ошибки
        public SearchResult(String taxId ) {
            this.taxId = taxId;
            this.name = "ОШИБКА";
            this.address = "ОШИБКА";
            this.type = "ОШИБКА";
            this.program = "ОШИБКА";
            this.list = "ОШИБКА";
            this.score = "ОШИБКА";
            this.status = "ОШИБКА";

        }

        // Полный конструктор для гибкой настройки
        public SearchResult(String taxId, String name, String address, String type,
                            String program, String list, String score, String status,
                            int rowNumber, String errorMessage) {
            this.taxId = taxId;
            this.name = name;
            this.address = address;
            this.type = type;
            this.program = program;
            this.list = list;
            this.score = score;
            this.status = status;
            this.rowNumber = rowNumber;
            this.errorMessage = errorMessage;
        }
    }
}