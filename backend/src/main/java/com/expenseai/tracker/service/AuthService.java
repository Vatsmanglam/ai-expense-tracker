package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.AuthResponse;
import com.expenseai.tracker.dto.LoginRequest;
import com.expenseai.tracker.dto.RegisterRequest;
import com.expenseai.tracker.dto.UpdateProfileRequest;
import com.expenseai.tracker.dto.UserProfileResponse;
import com.expenseai.tracker.entity.Role;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.DuplicateResourceException;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.UserRepository;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        User user = new User(
            request.fullName().trim(),
            normalizedEmail,
            passwordEncoder.encode(request.password()),
            Role.USER
        );
        user.setMonthlyIncome(request.monthlyIncome());
        User saved = userRepository.save(user);

        CustomUserPrincipal principal = new CustomUserPrincipal(saved);
        String token = jwtService.generateToken(principal);
        return AuthResponse.bearer(
            token,
            saved.getId(),
            saved.getFullName(),
            saved.getEmail(),
            saved.getRole(),
            saved.getMonthlyIncome()
        );
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );
        CustomUserPrincipal principal = (CustomUserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtService.generateToken(principal);
        return AuthResponse.bearer(
            token,
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            user.getMonthlyIncome()
        );
    }

    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return new UserProfileResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            user.getMonthlyIncome()
        );
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setFullName(request.fullName().trim());
        user.setMonthlyIncome(request.monthlyIncome());
        User saved = userRepository.save(user);
        return new UserProfileResponse(
            saved.getId(),
            saved.getFullName(),
            saved.getEmail(),
            saved.getRole(),
            saved.getMonthlyIncome()
        );
    }
}
