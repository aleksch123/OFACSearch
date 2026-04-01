package com.example.ofac.service;

import com.example.ofac.exception.ApplicationException;
import com.example.ofac.model.SanctionRecord;
import com.opencsv.CSVWriter;
import com.opencsv.CSVWriterBuilder;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
public class ResultWriterService {

    private static final String[] HEADER = {"originalName", "taxId", "Link"};

    public void writeResults(List<SanctionRecord> records, String outputPath) {
        writeResults(records, outputPath, StandardCharsets.UTF_8);
    }

    public void writeResults(List<SanctionRecord> records, String outputPath, Charset charset) {
        log.info("Запись результатов в файл: {} с кодировкой {}", outputPath, charset.displayName());

        try (Writer writer = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(outputPath), charset))) {

            // Настройка CSVWriter без кавычек
            CSVWriter csvWriter = (CSVWriter) new CSVWriterBuilder(writer)
                    .withSeparator(',')
                    .withQuoteChar(CSVWriter.NO_QUOTE_CHARACTER)  // Отключаем кавычки
                    .withEscapeChar('\\')
                    .withLineEnd(CSVWriter.DEFAULT_LINE_END)
                    .build();

            // Запись BOM для UTF-8 (опционально, для лучшей совместимости с Excel)
            if (charset.equals(StandardCharsets.UTF_8)) {
                writer.write('\uFEFF');
            }

            // Запись заголовка
            csvWriter.writeNext(HEADER);

            // Запись данных
            int writtenCount = 0;
            for (SanctionRecord record : records) {
                String link = record.getLink();
                if (link == null || link.isEmpty()) {
                    link = "Данные не обнаружены";
                }

                // Обработка полей: если в строке есть запятая или кавычки, нужно экранировать
                String originalName = formatFieldForCSV(record.getOriginalName());
                String taxId = formatFieldForCSV(record.getTaxId());
                String linkField = formatFieldForCSV(link);

                String[] line = {
                        originalName,
                        taxId,
                        linkField
                };
                csvWriter.writeNext(line);
                writtenCount++;
            }

            csvWriter.flush();
            log.info("Сохранено {} записей в файл: {}", writtenCount, outputPath);

        } catch (IOException e) {
            throw new ApplicationException("Ошибка записи результатов: " + e.getMessage(), e);
        }
    }

    /**
     * Форматирование поля для CSV без лишних кавычек
     * Если в поле есть запятая, кавычка или перенос строки, то поле нужно обернуть в кавычки
     */
    private String formatFieldForCSV(String field) {
        if (field == null || field.isEmpty()) {
            return "";
        }

        // Проверяем, нужно ли экранировать поле
        boolean needsQuoting = field.contains(",") ||
                field.contains("\"") ||
                field.contains("\n") ||
                field.contains("\r");

        if (needsQuoting) {
            // Экранируем кавычки внутри строки (удваиваем их)
            String escaped = field.replace("\"", "\"\"");
            return "\"" + escaped + "\"";
        }

        return field;
    }
}