package com.example.old.wc_bank_backend.controller;

import com.example.old.wc_bank_backend.entity.VirtualCardRequest;
import com.example.old.wc_bank_backend.entity.VirtualCardResponse;
import com.example.old.wc_bank_backend.repository.UserRepository;
import com.example.old.wc_bank_backend.service.VirtualCardService;
import jakarta.annotation.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("user")
public class UserController {

    @Resource
    UserRepository userRepository;
    @Resource
    VirtualCardService virtualCardService;

    public record UserCardsResponse(String userId, String username, List<String> ownedCards) {
    }

    private void requireCustomer(String customerId, String userId) {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("X-Customer-Id header is required");
        }
        if (!customerId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping
    public List<UserCardsResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserCardsResponse(user.getUserId(), user.getUsername(), user.getOwnedCards()))
                .toList();
    }

    @GetMapping("{userId}")
    public ResponseEntity<UserCardsResponse> getUser(@PathVariable String userId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireCustomer(customerId, userId);
        return userRepository.findById(userId)
                .map(user -> ResponseEntity.ok(new UserCardsResponse(user.getUserId(), user.getUsername(), user.getOwnedCards())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("{userId}/virtual-card")
    public ResponseEntity<VirtualCardResponse> createVirtualCard(
            @PathVariable String userId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId,
            @RequestBody VirtualCardRequest request) {
        requireCustomer(customerId, userId);
        return virtualCardService.createVirtualCard(userId, request.parentCardId());
    }
}
