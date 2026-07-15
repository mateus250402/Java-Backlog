package com.gamesbacklog;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;

@SpringBootApplication
public class GamesBacklogApplication {

    public static void main(String[] args) throws Exception {
        Path dbDir = Paths.get(System.getProperty("user.home"), ".games-backlog");
        java.nio.file.Files.createDirectories(dbDir);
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
                var os = System.getProperty("os.name", "").toLowerCase();
                if (os.contains("win")) {
                    new ProcessBuilder("cmd", "/c", "start", url).start();
                } else if (os.contains("mac")) {
                    new ProcessBuilder("open", url).start();
                } else {
                    new ProcessBuilder("xdg-open", url).start();
                }
            }
        };
    }
}
