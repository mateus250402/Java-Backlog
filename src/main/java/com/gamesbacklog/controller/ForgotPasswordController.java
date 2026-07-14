package com.gamesbacklog.controller;

import com.gamesbacklog.repository.UserRepository;
import com.gamesbacklog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ForgotPasswordController {

    private final AuthService authService;
    private final UserRepository userRepository;

    public ForgotPasswordController(AuthService authService, UserRepository userRepository) {
        this.authService = authService;
        this.userRepository = userRepository;
    }

    @GetMapping("/forgot-password")
    public String getForgotPassword(Model model) {
        model.addAttribute("activePage", "login");
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String postForgotPassword(
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            @RequestParam("confirmPassword") String confirmPassword,
            HttpServletRequest request,
            Model model) {
        var addr = request.getRemoteAddr();
        if (!"127.0.0.1".equals(addr) && !"::1".equals(addr) && !"0:0:0:0:0:0:0:1".equals(addr)) {
            model.addAttribute("error", "Esta operação só pode ser feita localmente (localhost).");
            model.addAttribute("activePage", "login");
            return "forgot-password";
        }

        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "As senhas não conferem.");
            model.addAttribute("activePage", "login");
            return "forgot-password";
        }

        if (password == null || password.length() < 3) {
            model.addAttribute("error", "A senha deve ter pelo menos 3 caracteres.");
            model.addAttribute("activePage", "login");
            return "forgot-password";
        }

        var userOpt = userRepository.findByEmail(email.trim().toLowerCase());
        if (userOpt.isEmpty()) {
            model.addAttribute("error", "Nenhum usuário encontrado com este e-mail.");
            model.addAttribute("activePage", "login");
            return "forgot-password";
        }

        var hash = authService.hashPassword(password);
        userRepository.updatePassword(email.trim().toLowerCase(), hash);
        return "redirect:/login?passwordReset=true";
    }
}
