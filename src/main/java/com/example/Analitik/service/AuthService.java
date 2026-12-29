package com.example.Analitik.service;

import com.example.Analitik.dto.ChangePasswordRequest;
import com.example.Analitik.dto.LoginRequest;
import com.example.Analitik.dto.RegistrationRequest;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.entity.User;
import com.example.Analitik.entity.Type.Role;
import com.example.Analitik.exception.UserNotFoundException;
import com.example.Analitik.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserResponse register(RegistrationRequest request) {
        String rawEmail = request.getEmail();
        String normalizedEmail = normalizeEmail(rawEmail);

        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Email не може бути порожнім або містити лише пробіли!"
            );
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException(
                    "Користувач із таким email уже зареєстрований!"
            );
        }

        if (request.getPassword() == null
                || request.getPassword().isBlank()
                || request.getPassword().length() < 12) {
            throw new IllegalArgumentException(
                    "Пароль не може бути порожнім, містити лише пробіли та має містити щонайменше 12 символів!"
            );
        }

        User user1 = new User();
        user1.setEmail(normalizedEmail);
        user1.setFirstName(request.getFirstName());
        user1.setLastname(request.getLastName());
        user1.setPassword(passwordEncoder.encode(request.getPassword()));
        user1.setRole(Role.USER);

        User savedUser;

        try {
            savedUser = userRepository.saveAndFlush(user1);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException(
                    "Користувач із таким email уже зареєстрований!", ex
            );
        }

        UserResponse response = new UserResponse();
        response.setId(savedUser.getId());
        response.setEmail(savedUser.getEmail());
        response.setFirstName(savedUser.getFirstName());
        response.setLastName(savedUser.getLastname());

        return response;
    }

    public String normalizeEmail(String email) {
        return email == null
                ? null
                : email.trim().toLowerCase(Locale.ROOT);
    }

    public UserResponse login(LoginRequest request) {
        String rawEmail = request.getEmail();

        if (rawEmail == null || rawEmail.isBlank()
                || request.getPassword() == null
                || request.getPassword().isBlank()) {
            throw new RuntimeException("Invalid email or password!");
        }

        String normalizedEmail = normalizeEmail(rawEmail);

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new UserNotFoundException("Invalid email or password!")
                );

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        )) {
            throw new RuntimeException("Invalid email or password!");
        }

        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setEmail(user.getEmail());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastname());

        return response;
    }

    public void changePassword(
            ChangePasswordRequest request,
            User user
    ) {
        String newPassword = request.getNewPassword();

        User existingUser = userRepository.findById(user.getId())
                .orElseThrow(() ->
                        new UserNotFoundException("There isn't this user!")
                );

        if (!passwordEncoder.matches(
                request.getOldPassword(),
                existingUser.getPassword()
        )) {
            throw new IllegalArgumentException(
                    "Введено невірний старий пароль!"
            );
        }

        if (newPassword == null
                || newPassword.isBlank()
                || newPassword.length() < 12) {
            throw new IllegalArgumentException(
                    "Новий пароль має містити щонайменше 12 символів і не бути порожнім!"
            );
        }

        existingUser.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(existingUser);
    }
}