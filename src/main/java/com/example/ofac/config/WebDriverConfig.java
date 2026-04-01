package com.example.ofac.config;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.WebDriverRunner;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.DesiredCapabilities;

@Slf4j
public class WebDriverConfig {

    private static boolean configured = false;

    // Настройки по умолчанию
    private static final String DEFAULT_BROWSER = "chrome";
    private static final boolean DEFAULT_HEADLESS = false;
    private static final long DEFAULT_TIMEOUT = 10000;
    private static final String DEFAULT_BROWSER_SIZE = "1920x1080";

    private WebDriverConfig() {
        // Приватный конструктор для утилитарного класса
    }

    /**
     * Инициализация конфигурации WebDriver с настройками по умолчанию
     */
    public static void init() {
        init(DEFAULT_BROWSER, DEFAULT_HEADLESS, DEFAULT_TIMEOUT, DEFAULT_BROWSER_SIZE);
    }

    /**
     * Инициализация конфигурации WebDriver с пользовательскими настройками
     */
    public static void init(String browser, boolean headless, long timeout, String browserSize) {
        if (configured) {
            log.warn("WebDriver уже сконфигурирован, повторная конфигурация пропущена");
            return;
        }

        log.info("Настройка WebDriver: browser={}, headless={}, timeout={}ms, size={}",
                browser, headless, timeout, browserSize);

        // Базовые настройки Selenide
        Configuration.browser = browser;
        Configuration.headless = headless;
        Configuration.timeout = timeout;
        Configuration.browserSize = browserSize;

        // Дополнительные настройки для стабильности
        Configuration.pageLoadTimeout = timeout;
        Configuration.clickViaJs = false;
        Configuration.screenshots = true;
        Configuration.savePageSource = false;
        Configuration.reportsFolder = "target/selenide-reports";

        // Настройка ChromeOptions
        if ("chrome".equalsIgnoreCase(browser)) {
            ChromeOptions chromeOptions = new ChromeOptions();

            // Общие аргументы для стабильности
            chromeOptions.addArguments("--disable-blink-features=AutomationControlled");
            chromeOptions.addArguments("--disable-extensions");
            chromeOptions.addArguments("--disable-popup-blocking");
            chromeOptions.addArguments("--disable-notifications");
            chromeOptions.addArguments("--no-sandbox");
            chromeOptions.addArguments("--disable-dev-shm-usage");
            chromeOptions.addArguments("--remote-allow-origins=*");

            // Для безголового режима
            if (headless) {
                chromeOptions.addArguments("--headless");
                chromeOptions.addArguments("--disable-gpu");
                chromeOptions.addArguments("--window-size=" + browserSize);
            }

            // Для работы в CI/CD среде
            if (System.getenv("CI") != null) {
                chromeOptions.addArguments("--disable-setuid-sandbox");
                chromeOptions.addArguments("--disable-logging");
                chromeOptions.addArguments("--log-level=3");
                chromeOptions.addArguments("--silent");
            }

            Configuration.browserCapabilities = chromeOptions;
        }

        // Настройка для Firefox (опционально)
        else if ("firefox".equalsIgnoreCase(browser)) {
            // Можно добавить настройки для Firefox при необходимости
            log.info("Firefox браузер выбран, используются настройки по умолчанию");
        }

        configured = true;
        log.info("WebDriver успешно сконфигурирован");
    }

    /**
     * Проверка наличия WebDriver сессии
     */
    public static boolean isWebDriverRunning() {
        return WebDriverRunner.hasWebDriverStarted();
    }

    /**
     * Получение текущего статуса конфигурации
     */
    public static boolean isConfigured() {
        return configured;
    }

    /**
     * Сброс конфигурации (для тестирования)
     */
    public static void reset() {
        configured = false;
        log.info("Конфигурация WebDriver сброшена");
    }

    /**
     * Класс-билдер для удобной настройки
     */
    public static class Builder {
        private String browser = DEFAULT_BROWSER;
        private boolean headless = DEFAULT_HEADLESS;
        private long timeout = DEFAULT_TIMEOUT;
        private String browserSize = DEFAULT_BROWSER_SIZE;

        public Builder browser(String browser) {
            this.browser = browser;
            return this;
        }

        public Builder headless(boolean headless) {
            this.headless = headless;
            return this;
        }

        public Builder timeout(long timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder browserSize(String browserSize) {
            this.browserSize = browserSize;
            return this;
        }

        public void build() {
            init(browser, headless, timeout, browserSize);
        }
    }
}