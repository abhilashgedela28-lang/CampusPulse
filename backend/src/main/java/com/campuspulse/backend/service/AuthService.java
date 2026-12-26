package com.campuspulse.backend.service;

import com.campuspulse.backend.dto.AuthResponse;
import com.campuspulse.backend.dto.LoginRequest;
import com.campuspulse.backend.dto.RegisterRequest;
import com.campuspulse.backend.entity.Department;
import com.campuspulse.backend.entity.User;
import com.campuspulse.backend.repository.DepartmentRepository;
import com.campuspulse.backend.repository.UserRepository;
import com.campuspulse.backend.security.JwtService;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

        private final UserRepository userRepository;
        private final DepartmentRepository departmentRepository;
        private final PasswordEncoder passwordEncoder;
        private final AuthenticationManager authenticationManager;
        private final JwtService jwtService;

        @Transactional
        public String register(RegisterRequest req) {
                String email = req.email().trim().toLowerCase();

                if (userRepository.existsByEmail(email)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
                }

                Department dept = departmentRepository.findById(req.departmentId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST, "Unknown department"));

                User user = User.builder()
                                .fullName(req.fullName().trim())
                                .email(email)
                                .passwordHash(passwordEncoder.encode(req.password()))
                                .department(dept)
                                .build(); // role defaults to USER
                userRepository.save(user);

                return email;
        }

        public AuthResponse login(LoginRequest req) {
                String email = req.email().trim().toLowerCase();

                Authentication auth = authenticationManager.authenticate(
                                new UsernamePasswordAuthenticationToken(email, req.password()));

                String role = auth.getAuthorities().iterator().next()
                                .getAuthority()
                                .replace("ROLE_", "");

                return new AuthResponse(
                                jwtService.generateAccessToken(email, List.of(role)),
                                "Bearer",
                                email,
                                role);
        }
}