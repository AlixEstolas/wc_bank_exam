package com.example.old.wc_bank_backend.controller;


import com.example.old.wc_bank_backend.service.UserService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("test/user")
public class TestController {

    @Resource
    UserService userService;

    @PostMapping
    private ResponseEntity<String> createSampleUsers() {
        return ResponseEntity.status(200).body("Here is your new user: " + userService.createUser().getUserId());
    }
}
