
package com.example.Analitik.controller;

import com.example.Analitik.dto.UserRequest;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.entity.Type.Role;
import com.example.Analitik.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // Отримати власний профіль
    @GetMapping("/api/users/me")
    public ResponseEntity<UserResponse> getMyProfile(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                userService.getUserByEmail(authentication.getName())
        );
    }

    // Отримати користувача за ID (адміністратор)
    @GetMapping("/api/admin/users/{id}")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                userService.getUserById(id)
        );
    }

    // Отримати всіх користувачів (адміністратор)
    @GetMapping("/api/admin/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(
                userService.getAllUsers()
        );
    }

    // Оновити користувача (адміністратор)
    @PutMapping("/api/admin/users/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @RequestBody UserRequest request
    ) {
        return ResponseEntity.ok(
                userService.updateUser(id, request)
        );
    }

    // Видалити користувача (адміністратор)
    @DeleteMapping("/api/admin/users/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id
    ) {
        userService.deleteUser(id);

        return ResponseEntity.noContent().build();
    }

    // Змінити роль користувача (адміністратор)
    @PatchMapping("/api/admin/users/{id}/role")
    public ResponseEntity<UserResponse> changeUserRole(
            @PathVariable Long id,
            @RequestParam Role role
    ) {
        return ResponseEntity.ok(
                userService.changeUserRole(id, role)
        );
    }
}
