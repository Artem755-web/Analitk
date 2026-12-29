package com.example.Analitik.service;

import com.example.Analitik.dto.UserRequest;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.entity.Type.Role;
import com.example.Analitik.entity.User;
import com.example.Analitik.exception.UserNotFoundException;
import com.example.Analitik.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public UserResponse getUserById(Long id){



        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User wasn't found!"));

        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setEmail(user.getEmail());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastname());
        return response;
    }

    public UserResponse getUserByEmail(String email){

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("користувача немає "));

        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setEmail(user.getEmail());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastname());
        return response;
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> getAllUsers() {

        List<User> users = userRepository.findAll();


        List<UserResponse> responses = new ArrayList<>();

        for (User user : users) {

            UserResponse response = new UserResponse();
            response.setId(user.getId());
            response.setEmail(user.getEmail());
            response.setFirstName(user.getFirstName());
            response.setLastName(user.getLastname());

            responses.add(response);
        }

        return responses;
    }


    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUser(Long id, UserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User wasn't found!"));

        if (userRepository.existsByEmailAndIdNot(request.getEmail(), id)) {
            throw new UserNotFoundException("Email is already taken!");
        }

        user.setEmail(request.getEmail());
        user.setFirstName(request.getFirst_Name());
        user.setLastname(request.getLast_Name());

        User updatedUser = userRepository.save(user);

        UserResponse response = new UserResponse();
        response.setId(updatedUser.getId());
        response.setEmail(updatedUser.getEmail());
        response.setFirstName(updatedUser.getFirstName());
        response.setLastName(updatedUser.getLastname());

        return response;
    }

    public void deleteUser(Long id){
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User is absent!"));

        userRepository.delete(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse changeUserRole(Long id, Role role){
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User is absent!"));

        user.setRole(role);
        User updatedUser = userRepository.save(user);

        UserResponse response = new UserResponse();
        response.setId(updatedUser.getId());
        response.setEmail(updatedUser.getEmail());
        response.setFirstName(updatedUser.getFirstName());
        response.setLastName(updatedUser.getLastname());

        return response;


    }


}
