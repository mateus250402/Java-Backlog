package com.gamesbacklog.controller;

import com.gamesbacklog.model.Game;
import com.gamesbacklog.repository.GameRepository;
import com.gamesbacklog.service.RecommendationService;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.ArrayList;
import java.util.List;

@Controller
public class TournamentController {

    private static final Logger log = LoggerFactory.getLogger(TournamentController.class);

    private final GameRepository gameRepository;
    private final RecommendationService recommendationService;

    public TournamentController(GameRepository gameRepository, RecommendationService recommendationService) {
        this.gameRepository = gameRepository;
        this.recommendationService = recommendationService;
    }

    private Integer getUserId(HttpSession session) {
        return (Integer) session.getAttribute("userId");
    }

    @GetMapping("/tournament")
    public String getTournament(HttpSession session, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        var allGames = gameRepository.findAllByUserId(userId);
        var backlogGames = allGames.stream()
            .filter(g -> !g.played())
            .toList();
        var shuffled = recommendationService.shuffleList(backlogGames);

        model.addAttribute("gameList", shuffled);
        model.addAttribute("view", "selection");
        return "tournament";
    }

    @PostMapping(value = "/tournament/start", produces = "text/html;charset=UTF-8")
    @ResponseBody
    public String postTournamentStart(@RequestParam(value = "game_ids", required = false) List<Integer> gameIds,
                                       HttpSession session) {
        var userId = getUserId(session);
        if (userId == null) return "<div class='alert alert-danger'>Não autenticado</div>";

        if (gameIds == null || gameIds.size() < 2) {
            return "<div class='alert alert-warning'>Selecione pelo menos 2 jogos.</div>";
        }

        var allGames = gameRepository.findAllByUserId(userId);
        var selectedGames = allGames.stream()
            .filter(g -> gameIds.contains(g.id()))
            .toList();
        var shuffled = recommendationService.shuffleList(selectedGames);

        if (shuffled.size() < 2) {
            return "<div class='alert alert-warning'>Selecione pelo menos 2 jogos.</div>";
        }

        var g1 = shuffled.get(0);
        var g2 = shuffled.get(1);
        var restIds = new ArrayList<Integer>();
        for (int i = 2; i < shuffled.size(); i++) {
            restIds.add(shuffled.get(i).id());
        }
        var total = shuffled.size();

        return renderBattle(g1, g2, restIds, total);
    }

    @PostMapping(value = "/tournament/vote", produces = "text/html;charset=UTF-8")
    @ResponseBody
    public String postTournamentVote(@RequestParam("winner_id") int winnerId,
                                      @RequestParam(value = "remaining_ids", required = false, defaultValue = "") String remainingIdsStr,
                                      @RequestParam(value = "total_count", required = false, defaultValue = "2") int total,
                                      HttpSession session) {
        var userId = getUserId(session);
        if (userId == null) return "<div class='alert alert-danger'>Não autenticado</div>";

        var allGames = gameRepository.findAllByUserId(userId);

        var winner = allGames.stream()
            .filter(g -> g.id() == winnerId)
            .findFirst()
            .orElse(null);
        if (winner == null) return "<div class='alert alert-danger'>Jogo não encontrado</div>";

        var remainingIds = new ArrayList<Integer>();
        if (remainingIdsStr != null && !remainingIdsStr.isBlank()) {
            for (var s : remainingIdsStr.split(",")) {
                var trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    try { remainingIds.add(Integer.parseInt(trimmed)); } catch (NumberFormatException ignored) {}
                }
            }
        }

        var remainingGames = allGames.stream()
            .filter(g -> remainingIds.contains(g.id()))
            .toList();

        if (remainingGames.isEmpty()) {
            return renderWinner(winner);
        }

        var next = remainingGames.get(0);
        var newRestIds = new ArrayList<Integer>();
        for (int i = 1; i < remainingGames.size(); i++) {
            newRestIds.add(remainingGames.get(i).id());
        }

        return renderBattle(winner, next, newRestIds, total);
    }

    private String renderBattle(Game g1, Game g2, List<Integer> restIds, int total) {
        var remaining = restIds.size();
        var progress = total > 0 ? (100 * (total - remaining - 1) / total) : 0;
        var remainingStr = String.join(",", restIds.stream().map(String::valueOf).toList());

        var sb = new StringBuilder();
        sb.append("<div class='fade-in text-center px-2'>");
        sb.append("<h2 class='mb-3 mb-md-4 fw-bold tournament-title'>Qual você prefere jogar?</h2>");
        sb.append("<div class='progress mb-4 shadow-sm' style='height: 12px; border-radius: 6px;'>");
        sb.append("<div class='progress-bar bg-warning progress-bar-striped progress-bar-animated' role='progressbar' style='width: ").append(progress).append("%'></div>");
        sb.append("</div>");
        sb.append("<div class='battle-container d-flex flex-column flex-md-row justify-content-center align-items-center gap-3 gap-md-4 mb-5'>");

        sb.append(renderBattleCard(g1, remainingStr, total));
        sb.append("<div class='vs-badge shadow-lg'>VS</div>");
        sb.append(renderBattleCard(g2, remainingStr, total));

        sb.append("</div></div>");
        return sb.toString();
    }

    private String renderBattleCard(Game g, String remainingIds, int total) {
        var hxVals = "{\"winner_id\":\"" + g.id() + "\",\"remaining_ids\":\"" + remainingIds + "\",\"total_count\":\"" + total + "\"}";

        var sb = new StringBuilder();
        sb.append("<div class='battle-wrapper w-100'>");
        sb.append("<div class='card battle-card shadow-lg hover-scale cursor-pointer'");
        sb.append(" hx-post='/tournament/vote'");
        sb.append(" hx-vals='").append(hxVals).append("'");
        sb.append(" hx-target='#tournament-container'");
        sb.append(" hx-swap='innerHTML transition:true'>");

        sb.append("<div class='position-relative overflow-hidden'>");
        if (g.coverUrl() != null && !g.coverUrl().isBlank()) {
            sb.append("<img src='").append(g.coverUrl()).append("' class='battle-img' alt='").append(g.title()).append("'>");
        } else {
            sb.append("<div class='bg-secondary text-white d-flex align-items-center justify-content-center battle-img'>Sem Capa</div>");
        }
        sb.append("<div class='battle-card-overlay d-md-none'>");
        sb.append("<h4 class='text-white fw-bold m-0'>").append(g.title()).append("</h4>");
        sb.append("</div></div>");

        sb.append("<div class='card-body p-2 p-md-3 bg-white d-none d-md-block'>");
        sb.append("<h4 class='card-title fw-bold m-0 text-truncate'>").append(g.title()).append("</h4>");
        if (g.platform() != null && !g.platform().isBlank()) {
            sb.append("<span class='badge bg-primary mt-1'>").append(g.platform()).append("</span>");
        }
        sb.append("</div></div></div>");
        return sb.toString();
    }

    private String renderWinner(Game g) {
        var sb = new StringBuilder();
        sb.append("<div class='fade-in text-center py-5'>");
        sb.append("<h1 class='display-3 mb-4'>🎉 Temos um vencedor!</h1>");
        sb.append("<div class='row justify-content-center mb-4'>");
        sb.append("<div class='col-md-5'>");
        sb.append("<div class='card shadow-lg border-warning border-4 overflow-hidden'>");

        if (g.coverUrl() != null && !g.coverUrl().isBlank()) {
            sb.append("<img src='").append(g.coverUrl()).append("' class='img-fluid' alt='").append(g.title()).append("'>");
        } else {
            sb.append("<div class='bg-secondary text-white p-5'>Sem Capa</div>");
        }

        sb.append("<div class='card-body bg-white'>");
        sb.append("<h2 class='fw-bold'>").append(g.title()).append("</h2>");
        sb.append("<p class='lead'>Você deve começar a jogar este hoje!</p>");
        sb.append("</div></div></div></div>");

        sb.append("<div class='d-flex justify-content-center gap-3'>");
        sb.append("<a href='/backlog' class='btn btn-outline-primary btn-lg'>Voltar ao Backlog</a>");
        sb.append("<a href='/tournament' class='btn btn-primary btn-lg'>Novo Torneio</a>");
        sb.append("</div></div>");
        return sb.toString();
    }
}
