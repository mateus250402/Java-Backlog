package com.gamesbacklog.config;

import com.gamesbacklog.service.IgdbAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAttributes {

    @Autowired
    private IgdbAuthService igdbAuthService;

    @ModelAttribute("apiConfigured")
    public boolean isApiConfigured() {
        return igdbAuthService.isConfigured();
    }
}
