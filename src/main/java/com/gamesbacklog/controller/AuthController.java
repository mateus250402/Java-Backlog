package com.gamesbacklog.controller;

import com.gamesbacklog.service.AuthService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/register")
    public String getRegister(Model model) {
        model.addAttribute("activePage", "register");
        return "register";
    }

    @PostMapping("/register")
    public String postRegister(
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            Model model) {
        var result = authService.register(email, password);
        if (result.error() == null) {
            return "redirect:/login?registered=true";
        }
        model.addAttribute("error", result.error());
        model.addAttribute("activePage", "register");
        return "register";
    }

    @GetMapping("/login")
    public String getLogin(Model model) {
        model.addAttribute("activePage", "login");
        return "login";
    }

    @PostMapping("/login")
    public String postLogin(
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            HttpSession session,
            Model model) {
        var result = authService.authenticate(email, password);
        if (result.error() == null) {
            session.setAttribute("userId", result.userId());
            return "redirect:/backlog";
        }
        model.addAttribute("error", result.error());
        model.addAttribute("activePage", "login");
        return "login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
