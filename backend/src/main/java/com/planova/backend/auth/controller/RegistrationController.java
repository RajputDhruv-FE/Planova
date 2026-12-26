package com.planova.backend.auth.controller;

import com.planova.backend.auth.dto.request.RegistrationRequest;
import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.service.RegistrationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RegistrationController {
    private final RegistrationService registrations;

    @Autowired
    public RegistrationController(RegistrationService registrations) {
        this.registrations = registrations;
    }

    @PostMapping(path = "/api/v1/auth/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserProfileResponse> register(@RequestBody RegistrationRequest request) {
        UserProfileResponse profile = registrations.register(RequestFields.text(request.getName()),
                RequestFields.text(request.getEmail()), RequestFields.text(request.getPassword()));
        return ResponseEntity.status(201).body(profile);
    }
}
