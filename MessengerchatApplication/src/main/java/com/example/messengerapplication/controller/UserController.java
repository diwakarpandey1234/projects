package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.UpdateProfileRequest;
import com.example.messengerapplication.DTO.UserProfileResponse;
import com.example.messengerapplication.DTO.UserSearchResponseDTO;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.UserRepository;
import com.example.messengerapplication.service.UserProfileService;
import com.example.messengerapplication.service.UserSearchService;
import jakarta.validation.Valid;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/user")
public class UserController {

    private final UserSearchService userSearchService;
    private final UserProfileService userProfileService;
    private final UserRepository userRepository;

    public UserController(
            UserSearchService userSearchService,
            UserProfileService userProfileService,
            UserRepository userRepository
    ) {
        this.userSearchService = userSearchService;
        this.userProfileService = userProfileService;
        this.userRepository = userRepository;
    }




    @GetMapping("/me")
    public UserProfileResponse getMyProfile(@NonNull Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsernameIgnoreCase(username);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Username not found");
        }

        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getCreatedAt()
        );
    }




    @PutMapping("/me")
    public UserProfileResponse updateMyProfile(
            @NonNull Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return userProfileService.updateUserProfile(authentication.getName(), request);
    }





    @GetMapping("/search")
    public Page<UserSearchResponseDTO> searchUser(
            @NonNull Authentication authentication,
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return userSearchService.searchUsers(
                authentication.getName(),
                query,
                page,
                size
        );
    }





}
