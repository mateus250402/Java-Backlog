package com.gamesbacklog.service;

import com.gamesbacklog.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public String hashPassword(String password) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var bytes = digest.digest(password.getBytes());
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public record RegisterResult(int userId, String error) {}

    public RegisterResult register(String email, String password) {
        if (email == null || email.isBlank()) {
            return new RegisterResult(-1, "Preencha o e-mail para criar sua conta.");
        }
        if (password == null || password.isBlank()) {
            return new RegisterResult(-1, "Preencha a senha para criar sua conta.");
        }
        var hash = hashPassword(password);
        try {
            var userId = userRepository.insert(email.trim().toLowerCase(), hash);
            return new RegisterResult(userId, null);
        } catch (DuplicateKeyException e) {
            return new RegisterResult(-1, "Esse e-mail já está em uso. Tente outro ou faça login.");
        } catch (Exception e) {
            return new RegisterResult(-1, "Não foi possível concluir seu cadastro agora. Tente novamente em instantes.");
        }
    }

    public record AuthResult(int userId, String error) {}

    public AuthResult authenticate(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return new AuthResult(-1, "Preencha e-mail e senha para fazer login.");
        }
        var userOpt = userRepository.findByEmail(email.trim().toLowerCase());
        if (userOpt.isEmpty()) {
            return new AuthResult(-1, "E-mail ou senha incorretos.");
        }
        var user = userOpt.get();
        var hash = hashPassword(password);
        if (!user.passwordHash().equals(hash)) {
            return new AuthResult(-1, "E-mail ou senha incorretos.");
        }
        return new AuthResult(user.id(), null);
    }
}
