package com.example.ofac.service;

import com.example.ofac.exception.ApplicationException;
import com.example.ofac.model.SanctionRecord;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class CsvReaderService {

    private static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;
    private static final String DELIMITER = ",";

    public List<SanctionRecord> readRecords(String filePath) {
        return readRecords(filePath, DEFAULT_CHARSET);
    }

    public List<SanctionRecord> readRecords(String filePath, Charset charset) {
        List<SanctionRecord> records = new ArrayList<>();

        log.info("Чтение файла: {} с кодировкой {}", filePath, charset.displayName());

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(filePath), charset))) {

            // Пропускаем BOM если есть
            reader.mark(1);
            int firstChar = reader.read();
            if (firstChar != '\uFEFF') {
                reader.reset();
            }

            String line;
            int lineNumber = 0;
            boolean hasHeader = true; // Предполагаем, что есть заголовок

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                // Пропускаем пустые строки
                if (line.trim().isEmpty()) {
                    continue;
                }

                // Парсим строку CSV
                List<String> fields = parseCSVLine(line);

                if (fields.isEmpty()) {
                    log.warn("Строка {}: не удалось распарсить", lineNumber);
                    continue;
                }

                // Пропускаем заголовок
                if (lineNumber == 1 && hasHeader) {
                    log.info("Заголовок: {}", String.join(", ", fields));
                    continue;
                }

                if (fields.size() < 2) {
                    log.warn("Строка {}: недостаточно полей ({})", lineNumber, fields.size());
                    continue;
                }

                String originalName = cleanField(fields.get(0));
                String taxId = cleanField(fields.get(1));

                if (taxId.isEmpty()) {
                    log.warn("Строка {}: taxId пуст, пропускаем", lineNumber);
                    continue;
                }

                records.add(new SanctionRecord(originalName, taxId));
            }

            log.info("Успешно прочитано записей: {}", records.size());

        } catch (FileNotFoundException e) {
            throw new ApplicationException("Файл не найден: " + filePath, e);
        } catch (IOException e) {
            throw new ApplicationException("Ошибка чтения файла: " + e.getMessage(), e);
        }

        return records;
    }

    /**
     * Парсинг CSV строки с поддержкой кавычек
     */
    private List<String> parseCSVLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                // Проверяем на экранированную кавычку
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    currentField.append('"');
                    i++; // Пропускаем следующую кавычку
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                // Конец поля
                result.add(currentField.toString());
                currentField = new StringBuilder();
            } else {
                currentField.append(c);
            }
        }

        // Добавляем последнее поле
        result.add(currentField.toString());

        return result;
    }

    /**
     * Очистка поля от лишних символов
     */
    private String cleanField(String field) {
        if (field == null) {
            return "";
        }

        String cleaned = field.trim();

        // Удаляем окружающие кавычки, если они есть
        if (cleaned.length() >= 2) {
            if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                cleaned = cleaned.substring(1, cleaned.length() - 1);
                // Восстанавливаем экранированные кавычки
                cleaned = cleaned.replace("\"\"", "\"");
            }
        }

        return cleaned.trim();
    }
}