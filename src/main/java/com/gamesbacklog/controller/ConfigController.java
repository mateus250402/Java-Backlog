package com.gamesbacklog.controller;

import com.gamesbacklog.service.IgdbAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ConfigController {

    @Autowired
    private IgdbAuthService igdbAuthService;

    @GetMapping("/api-config")
    public String getApiConfig(Model model) {
        var clientId = igdbAuthService.getClientId();
        if (clientId != null && !clientId.isEmpty()) {
            model.addAttribute("clientId", clientId);
        }
        model.addAttribute("activePage", "config");
        return "api-config";
    }

    @PostMapping("/api-config")
    public String postApiConfig(
            @RequestParam("clientId") String clientId,
            @RequestParam("clientSecret") String clientSecret,
            @RequestParam(value = "redirect", required = false) String redirect,
            Model model) {
        String error = igdbAuthService.validateAndSave(clientId.trim(), clientSecret.trim());
        if (error == null) {
            var dest = redirect != null && !redirect.isEmpty() ? redirect : "/";
            var sep = dest.contains("?") ? "&" : "?";
            return "redirect:" + dest + sep + "apiSaved=true";
        } else {
            model.addAttribute("error", error);
            model.addAttribute("clientId", clientId);
            model.addAttribute("activePage", "config");
            return "api-config";
        }
    }
}
