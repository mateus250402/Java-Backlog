package com.gamesbacklog;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.awt.Desktop;
import java.net.URI;

@SpringBootApplication
public class GamesBacklogApplication {

    public static void main(String[] args) {
        SpringApplication.run(GamesBacklogApplication.class, args);
    }

    private static volatile boolean browserOpened = false;

    @Bean
    ApplicationRunner openBrowser() {
        return args -> {
            if (browserOpened) return;
            browserOpened = true;
            var url = "http://localhost:8080/";
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                new ProcessBuilder("xdg-open", url).start();
            }
        };
    }
}
