package com.gamesbacklog.controller;

import com.gamesbacklog.model.GameResult;
import com.gamesbacklog.service.GameService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    private Integer getUserId(HttpSession session) {
        return (Integer) session.getAttribute("userId");
    }

    @GetMapping("/add")
    public String getAdd(@RequestParam(value = "name", required = false) String name,
                         @RequestParam(value = "source", required = false) String source,
                         Model model) {
        model.addAttribute("name", name != null ? name : "");
        model.addAttribute("source", source);
        model.addAttribute("activePage", "add");
        return "add-game";
    }

    @GetMapping("/game-selection")
    public String getGameSelection(@RequestParam(value = "name", required = false, defaultValue = "") String name,
                                   @RequestParam(value = "score", required = false, defaultValue = "") String score,
                                   @RequestParam(value = "platform", required = false, defaultValue = "PC") String platform,
                                   @RequestParam(value = "played", required = false) String played,
                                   @RequestParam(value = "platinumed", required = false) String platinumed,
                                   @RequestParam(value = "source", required = false) String source,
                                   Model model) {
        List<GameResult> gameResults = gameService.searchGames(name);

        if (name != null && !name.isBlank() && gameResults.isEmpty()) {
            model.addAttribute("searchError",
                "Nenhum resultado encontrado para \"" + name + "\".");
        } else if (name != null && !name.isBlank()) {
            String msg = gameResults.size() + " resultado(s) encontrado(s)";
            if (gameResults.size() >= 20) msg += " (mostrando as 20 primeiras)";
            model.addAttribute("searchResultCount", msg);
        }

        if (gameResults.isEmpty() && name != null && !name.isBlank()) {
            model.addAttribute("showNoResults", true);
            String error = (String) model.getAttribute("searchError");
            if (error == null) {
                model.addAttribute("searchError", "Verifique o nome digitado ou sua conexão com a internet.");
            }
        }

        model.addAttribute("originalName", name);
        model.addAttribute("score", score);
        model.addAttribute("platform", platform);
        model.addAttribute("source", source);
        model.addAttribute("gameResults", gameResults);
        model.addAttribute("activePage", "add");
        return "game-selection";
    }

    @GetMapping("/confirm")
    public String getConfirm(@RequestParam(value = "name", required = false, defaultValue = "") String name,
                             @RequestParam(value = "score", required = false, defaultValue = "") String score,
                             @RequestParam(value = "platform", required = false, defaultValue = "PC") String platform,
                             @RequestParam(value = "played", required = false) String played,
                             @RequestParam(value = "platinumed", required = false) String platinumed,
                             @RequestParam(value = "cover_url", required = false) String coverUrl,
                             @RequestParam(value = "source", required = false) String source,
                             Model model) {
        boolean isPlayed = "on".equals(played);
        boolean isPlatinumed = "on".equals(platinumed);

        model.addAttribute("name", name);
        model.addAttribute("score", score);
        model.addAttribute("platform", platform);
        model.addAttribute("played", isPlayed);
        model.addAttribute("platinumed", isPlatinumed);
        model.addAttribute("coverUrl", coverUrl != null ? coverUrl : "");
        model.addAttribute("source", source);
        model.addAttribute("activePage", "add");
        return "confirm";
    }

    @PostMapping("/confirm")
    public String postConfirm(@RequestParam(value = "name", required = false) String name,
                              @RequestParam(value = "cover_url", required = false) String coverUrl,
                              @RequestParam(value = "original_name", required = false) String originalName,
                              @RequestParam(value = "source", required = false) String source,
                              @RequestParam(value = "score", required = false, defaultValue = "") String scoreText,
                              @RequestParam(value = "platform", required = false, defaultValue = "PC") String platform,
                              @RequestParam(value = "played", required = false) String played,
                              @RequestParam(value = "platinumed", required = false) String platinumed,
                              HttpSession session, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        boolean isPlayed = "on".equals(played);
        boolean isPlatinumed = "on".equals(platinumed);

        double score;
        if (scoreText.isEmpty() || "0".equals(scoreText)) {
            score = 0.0;
        } else {
            try {
                score = Double.parseDouble(scoreText);
            } catch (NumberFormatException e) {
                return buildConfirmWithError(model, name, scoreText, platform, coverUrl, isPlayed, isPlatinumed, source,
                        "Informe uma nota válida entre 0 e 10 ou deixe o campo em branco.");
            }
        }

        if (name == null || name.isBlank() || platform == null || platform.isBlank()) {
            return buildConfirmWithError(model, name != null ? name : "", scoreText, platform, coverUrl, isPlayed, isPlatinumed, source,
                    "Confira os dados do jogo antes de confirmar.");
        }

        try {
            gameService.saveGame(userId, name, score, platform, coverUrl, isPlayed, isPlatinumed);
        } catch (Exception e) {
            return buildConfirmWithError(model, name, scoreText, platform, coverUrl, isPlayed, isPlatinumed, source,
                    "Não foi possível salvar esse jogo agora. Tente novamente em instantes.");
        }

        if ("recomend".equals(source)) {
            return "redirect:/recomend";
        }
        if (originalName != null && !originalName.isBlank()) {
            return "redirect:/game-selection?name=" + originalName + "&score=&platform=PC";
        }
        return "redirect:/add";
    }

    private String buildConfirmWithError(Model model, String name, String score, String platform, String coverUrl,
                                         boolean played, boolean platinumed, String source, String error) {
        model.addAttribute("name", name != null ? name : "");
        model.addAttribute("score", score);
        model.addAttribute("platform", platform);
        model.addAttribute("played", played);
        model.addAttribute("platinumed", platinumed);
        model.addAttribute("coverUrl", coverUrl != null ? coverUrl : "");
        model.addAttribute("source", source);
        model.addAttribute("error", error);
        model.addAttribute("activePage", "add");
        return "confirm";
    }
}
