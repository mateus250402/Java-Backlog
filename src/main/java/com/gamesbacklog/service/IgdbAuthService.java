package com.gamesbacklog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.reactive.JdkClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.Properties;

@Service
public class IgdbAuthService {

    private static final Logger log = LoggerFactory.getLogger(IgdbAuthService.class);
    private static final String CONFIG_FILE = "config.properties";
    private static final String OAUTH_URL = "https://id.twitch.tv/oauth2/token";

    private String clientId;
    private String clientSecret;
    private String bearerToken;
    private Instant tokenExpiry;
    private volatile boolean configured = false;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public IgdbAuthService() {
        this.webClient = WebClient.builder()
                .clientConnector(new JdkClientHttpConnector(HttpClient.newHttpClient()))
                .build();
        this.objectMapper = new ObjectMapper();
        loadConfig();
    }

    public boolean isConfigured() {
        return configured;
    }

    public String getClientId() {
        return clientId;
    }

    public synchronized String getBearerToken() {
        if (bearerToken == null || (tokenExpiry != null && Instant.now().isAfter(tokenExpiry))) {
            refreshToken();
        }
        return bearerToken;
    }

    private void refreshToken() {
        if (clientId == null || clientId.isEmpty() || clientSecret == null || clientSecret.isEmpty()) {
            configured = false;
            return;
        }
        try {
            String body = "client_id=" + clientId
                    + "&client_secret=" + clientSecret
                    + "&grant_type=client_credentials";

            String response = webClient.post()
                    .uri(OAUTH_URL)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(30));

            if (response != null) {
                JsonNode json = objectMapper.readTree(response);
                bearerToken = json.get("access_token").asText();
                int expiresIn = json.get("expires_in").asInt();
                tokenExpiry = Instant.now().plusSeconds(expiresIn - 300);
                configured = true;
            }
        } catch (Exception e) {
            log.error("Failed to refresh IGDB token: {}", e.getMessage());
            bearerToken = null;
            configured = false;
        }
    }

    public synchronized String validateAndSave(String newClientId, String newClientSecret) {
        try {
            String body = "client_id=" + newClientId
                    + "&client_secret=" + newClientSecret
                    + "&grant_type=client_credentials";

            String response = webClient.post()
                    .uri(OAUTH_URL)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(30));

            if (response != null) {
                JsonNode json = objectMapper.readTree(response);
                var tokenNode = json.get("access_token");
                if (tokenNode == null) {
                    var msg = json.has("message") ? json.get("message").asText() : "Resposta inesperada da Twitch";
                    log.warn("IGDB auth failed: {}", msg);
                    return "Erro da Twitch: " + msg;
                }
                bearerToken = tokenNode.asText();
                int expiresIn = json.get("expires_in").asInt();
                tokenExpiry = Instant.now().plusSeconds(expiresIn - 300);
                this.clientId = newClientId;
                this.clientSecret = newClientSecret;
                configured = true;
                saveConfig();
                return null;
            }
            return "Resposta vazia da Twitch. Tente novamente.";
        } catch (Exception e) {
            log.error("IGDB auth error: {}", e.getMessage(), e);
            var msg = e.getMessage();
            if (msg != null && msg.contains("Connection refused")) {
                return "Nao foi possivel conectar a Twitch. Verifique sua conexao de internet.";
            }
            if (msg != null && (msg.contains("timed out") || msg.contains("Timeout"))) {
                return "Tempo limite excedido ao contactar a Twitch. Verifique sua conexao.";
            }
            return "Erro ao validar credenciais: " + (msg != null ? msg : "desconhecido");
        }
    }

    private void loadConfig() {
        Path path = Paths.get(CONFIG_FILE);
        if (!Files.exists(path)) {
            createDefaultConfig();
            return;
        }
        try (InputStream in = Files.newInputStream(path)) {
            Properties props = new Properties();
            props.load(in);
            clientId = props.getProperty("igdb.client-id", "");
            clientSecret = props.getProperty("igdb.client-secret", "");
            configured = !clientId.isEmpty() && !clientSecret.isEmpty();
            if (configured) {
                refreshToken();
            }
        } catch (IOException e) {
            configured = false;
        }
    }

    private void createDefaultConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("igdb.client-id", "");
            props.setProperty("igdb.client-secret", "");
            try (OutputStream out = Files.newOutputStream(Paths.get(CONFIG_FILE))) {
                props.store(out, "IGDB API Credentials");
            }
        } catch (IOException e) {
            // silent
        }
        configured = false;
    }

    private void saveConfig() {
        try {
            Properties props = new Properties();
            props.setProperty("igdb.client-id", clientId != null ? clientId : "");
            props.setProperty("igdb.client-secret", clientSecret != null ? clientSecret : "");
            try (OutputStream out = Files.newOutputStream(Paths.get(CONFIG_FILE))) {
                props.store(out, "IGDB API Credentials");
            }
        } catch (IOException e) {
            // silent
        }
    }

    public static WebClient.Builder webClientBuilder() {
        return WebClient.builder()
                .clientConnector(new JdkClientHttpConnector(HttpClient.newHttpClient()))
                .codecs(cfg -> cfg.defaultCodecs().maxInMemorySize(4 * 1024 * 1024));
    }
}
