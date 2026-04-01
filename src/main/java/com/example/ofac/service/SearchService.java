package com.example.ofac.service;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.SelenideElement;
import com.example.ofac.config.WebDriverConfig;
import com.example.ofac.exception.ApplicationException;
import com.example.ofac.model.SanctionRecord;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;

import java.util.ArrayList;
import java.util.List;

import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.Selenide.*;

@Slf4j
public class SearchService {

    private static final String ID_INPUT_SELECTOR = "//*[@id=\"ctl00_MainContent_txtID\"]";
    private static final String SEARCH_BUTTON_SELECTOR = "//*[@id=\"ctl00_MainContent_btnSearch\"]";
    private static final String RESULTS_TABLE_SELECTOR = "//table[@id='gvSearchResults']";
    private static final String RESULT_LINK_SELECTOR = "//table[@id='gvSearchResults']//tr//td[1]/a";
    private static final String NO_RESULTS_SELECTOR = "//*[contains(text(), 'No records found')]";
    private static final String ERROR_MESSAGE_SELECTOR = "//*[contains(text(), 'error') or contains(text(), 'Error')]";

    public SearchService() {
        configureWebDriver();
    }

    public SearchService(boolean headless) {
        configureWebDriver(headless);
    }

    public SearchService(String browser, boolean headless, long timeout, String browserSize) {
        configureWebDriver(browser, headless, timeout, browserSize);
    }

    private void configureWebDriver() {
        WebDriverConfig.init();
    }

    private void configureWebDriver(boolean headless) {
        WebDriverConfig.init("chrome", headless, 10000, "1920x1080");
    }

    private void configureWebDriver(String browser, boolean headless, long timeout, String browserSize) {
        WebDriverConfig.init(browser, headless, timeout, browserSize);
    }

    public List<SanctionRecord> searchRecords(List<SanctionRecord> records, String baseUrl) {
        List<SanctionRecord> results = new ArrayList<>();

        try {
            log.info("Открытие страницы: {}", baseUrl);
            open(baseUrl);
            sleep(10000);

            // Ждем загрузки страницы
            $(By.xpath(ID_INPUT_SELECTOR)).shouldBe(visible, enabled);
            log.info("Страница загружена, готов к поиску");

            int processed = 0;
            for (int i = 0; i < records.size(); i++) {
                SanctionRecord record = records.get(i);
                processed++;
                log.info("Обработка записи {}/{}: Tax ID = {}, Name = {}",
                        processed, records.size(), record.getTaxId(), record.getOriginalName());

                String link = performSearch(record.getTaxId(), baseUrl);
                record.setLink(link);
                results.add(record);

                // Небольшая задержка между запросами для предотвращения блокировки
                if (i < records.size() - 1) {
                    sleep(1500);
                }
            }

        } catch (Exception e) {
            throw new ApplicationException("Ошибка при выполнении поиска: " + e.getMessage(), e);
        } finally {
            Selenide.closeWebDriver();
        }

        return results;
    }

    private String performSearch(String taxId, String baseUrl) {
        try {
            log.debug("Поиск по Tax ID: {}", taxId);

            // Очистка поля ввода
            SelenideElement inputField = $(By.xpath(ID_INPUT_SELECTOR));
            inputField.clear();
            inputField.setValue(taxId);

            // Нажатие кнопки поиска
            $(By.xpath(SEARCH_BUTTON_SELECTOR)).click();

            // Ждем загрузки результатов
            sleep(2000);

            // Проверка наличия ошибок
            if (isErrorPresent()) {
                log.warn("Обнаружена ошибка на странице для Tax ID {}", taxId);
                return "Ошибка при поиске";
            }

            // Проверка наличия результатов
            if (isNoResultsFound()) {
                log.info("Результаты для Tax ID {} не найдены", taxId);
                return "Данные не обнаружены";
            }

            // Поиск ссылки в результатах
            String link = extractResultLink(baseUrl);
            if (link != null && !link.isEmpty()) {
                log.info("Найдена ссылка для Tax ID {}: {}", taxId, link);
                return link;
            }

            log.warn("Ссылка не найдена для Tax ID {}", taxId);
            return "Данные не обнаружены";

        } catch (TimeoutException e) {
            log.error("Таймаут при поиске для Tax ID {}: {}", taxId, e.getMessage());
            return "Таймаут при поиске";
        } catch (Exception e) {
            log.error("Ошибка при поиске для Tax ID {}: {}", taxId, e.getMessage());
            return "Ошибка при поиске";
        }
    }

    private String extractResultLink(String baseUrl) {
        try {
            // Проверяем наличие таблицы результатов
            SelenideElement resultsTable = $(By.xpath(RESULTS_TABLE_SELECTOR));
            if (!resultsTable.exists()) {
                log.debug("Таблица результатов не найдена");
                return null;
            }

            // Ищем ссылку в первой строке таблицы
            SelenideElement linkElement = $(By.xpath(RESULT_LINK_SELECTOR));

            if (linkElement.exists() && linkElement.isDisplayed()) {
                String href = linkElement.getAttribute("href");
                if (href != null && !href.isEmpty()) {
                    // Формируем полный URL
                    if (href.startsWith("http")) {
                        return href;
                    } else if (href.startsWith("/")) {
                        return baseUrl + href;
                    } else {
                        return baseUrl + "/" + href;
                    }
                }
            }

            // Альтернативный поиск: ищем любую ссылку в таблице
            ElementsCollection links = $$(By.xpath("//table[@id='gvSearchResults']//a"));
            if (!links.isEmpty()) {
                String href = links.get(0).getAttribute("href");
                if (href != null && !href.isEmpty()) {
                    return href.startsWith("http") ? href : baseUrl + href;
                }
            }

        } catch (Exception e) {
            log.debug("Ошибка при извлечении ссылки: {}", e.getMessage());
        }

        return null;
    }

    private boolean isNoResultsFound() {
        try {
            SelenideElement noResultsElement = $(By.xpath(NO_RESULTS_SELECTOR));
            return noResultsElement.exists() && noResultsElement.isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isErrorPresent() {
        try {
            SelenideElement errorElement = $(By.xpath(ERROR_MESSAGE_SELECTOR));
            return errorElement.exists() && errorElement.isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    private void sleep(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApplicationException("Прервано ожидание", e);
        }
    }
}