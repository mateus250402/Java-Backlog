package com.gamesbacklog.controller;

import com.gamesbacklog.model.Game;
import com.gamesbacklog.repository.GameRepository;
import com.gamesbacklog.util.GameFilterUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class BacklogController {

    private final GameRepository gameRepository;

    public BacklogController(GameRepository gameRepository) {
        this.gameRepository = gameRepository;
    }

    private Integer getUserId(HttpSession session) {
        return (Integer) session.getAttribute("userId");
    }

    private boolean isHtmx(HttpServletRequest request) {
        return "true".equals(request.getHeader("HX-Request"));
    }

    private void addFilterParams(Model model, HttpServletRequest request) {
        model.addAttribute("search", param(request, "search"));
        model.addAttribute("platform", param(request, "platform"));
        model.addAttribute("sort", param(request, "sort", "recent"));
        model.addAttribute("wantToPlay", "on".equals(request.getParameter("want_to_play")));
        model.addAttribute("played", "on".equals(request.getParameter("played")));
        model.addAttribute("platinumed", "on".equals(request.getParameter("platinumed")));
    }

    private static String param(HttpServletRequest req, String name) {
        var v = req.getParameter(name);
        return v != null ? v : "";
    }

    private static String param(HttpServletRequest req, String name, String def) {
        var v = req.getParameter(name);
        return v != null ? v : def;
    }

    @GetMapping("/backlog")
    public String getBacklog(HttpSession session, HttpServletRequest request, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        addFilterParams(model, request);

        var allGames = gameRepository.findAllByUserId(userId);
        var search = model.getAttribute("search").toString();
        var platform = model.getAttribute("platform").toString();
        var sort = model.getAttribute("sort").toString();
        boolean wantToPlay = (boolean) model.getAttribute("wantToPlay");
        boolean played = (boolean) model.getAttribute("played");
        boolean platinumed = (boolean) model.getAttribute("platinumed");

        var wantToPlayObj = wantToPlay ? Boolean.TRUE : null;
        var playedObj = played ? Boolean.TRUE : null;
        var platinumedObj = platinumed ? Boolean.TRUE : null;

        var filtered = GameFilterUtil.filterGames(allGames, platform, search, wantToPlayObj, playedObj, platinumedObj);
        var sorted = GameFilterUtil.sortGames(filtered, sort);

        model.addAttribute("games", sorted);
        model.addAttribute("activePage", "backlog");
        model.addAttribute("htmx", isHtmx(request));
        return "backlog";
    }

    @PostMapping("/edit/{id}")
    public String postEdit(
            @PathVariable int id,
            @RequestParam("name") String name,
            @RequestParam("edit_platform") String platform,
            @RequestParam(value = "score", required = false) String scoreStr,
            @RequestParam(value = "edit_played", required = false) String playedStr,
            @RequestParam(value = "edit_platinumed", required = false) String platinumedStr,
            @RequestParam(value = "cover_url", required = false) String coverUrl,
            HttpSession session, HttpServletRequest request, HttpServletResponse response, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        boolean played = "on".equals(playedStr);
        boolean platinumed = played && "on".equals(platinumedStr);
        double score;
        if (!played || scoreStr == null || scoreStr.isBlank() || "0".equals(scoreStr)) {
            score = 0.0;
        } else {
            try {
                score = Double.parseDouble(scoreStr);
                if (score < 0 || score > 10) {
                    model.addAttribute("editError", "Informe uma nota válida entre 0 e 10.");
                    addFilterParams(model, request);
                    return renderBacklogWithError(userId, model, request, response);
                }
            } catch (NumberFormatException e) {
                model.addAttribute("editError", "Informe uma nota válida entre 0 e 10.");
                addFilterParams(model, request);
                return renderBacklogWithError(userId, model, request, response);
            }
        }

        // TODO: buscar gêneros e temas via IGDB API (IgdbClient.searchMultipleGames)
        String genres = null;
        String themes = null;

        try {
            gameRepository.update(id, name, score, platform, coverUrl, played, platinumed, genres, themes);
        } catch (Exception e) {
            model.addAttribute("editError", "Não foi possível salvar as alterações. Tente novamente.");
            addFilterParams(model, request);
            return renderBacklogWithError(userId, model, request, response);
        }

        var htmx = isHtmx(request);
        if (htmx) {
            response.setHeader("HX-Trigger", "{\"edit-saved\":true}");
        }
        model.addAttribute("htmx", htmx);
        addFilterParams(model, request);
        return renderBacklog(userId, model, request);
    }

    @PostMapping("/delete/{id}")
    public String postDelete(
            @PathVariable int id,
            HttpSession session, HttpServletRequest request, Model model) {
        var userId = getUserId(session);
        if (userId == null) return "redirect:/login";

        gameRepository.deleteById(id);

        model.addAttribute("htmx", isHtmx(request));
        addFilterParams(model, request);
        return renderBacklog(userId, model, request);
    }

    private String renderBacklog(int userId, Model model, HttpServletRequest request) {
        var allGames = gameRepository.findAllByUserId(userId);
        var search = param(request, "search");
        var platform = param(request, "platform");
        var sort = param(request, "sort", "recent");
        boolean wantToPlay = "on".equals(request.getParameter("want_to_play"));
        boolean played = "on".equals(request.getParameter("played"));
        boolean platinumed = "on".equals(request.getParameter("platinumed"));

        var wantToPlayObj = wantToPlay ? Boolean.TRUE : null;
        var playedObj = played ? Boolean.TRUE : null;
        var platinumedObj = platinumed ? Boolean.TRUE : null;

        var filtered = GameFilterUtil.filterGames(allGames, platform, search, wantToPlayObj, playedObj, platinumedObj);
        var sorted = GameFilterUtil.sortGames(filtered, sort);

        model.addAttribute("games", sorted);
        model.addAttribute("activePage", "backlog");
        return "backlog";
    }

    private String renderBacklogWithError(int userId, Model model, HttpServletRequest request, HttpServletResponse response) {
        model.addAttribute("htmx", isHtmx(request));
        if (isHtmx(request)) {
            response.setHeader("HX-Reswap", "none");
        }
        return renderBacklog(userId, model, request);
    }
}
