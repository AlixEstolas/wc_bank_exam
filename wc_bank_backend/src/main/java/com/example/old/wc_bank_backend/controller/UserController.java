package com.example.old.wc_bank_backend.controller;

import com.example.old.wc_bank_backend.entity.VirtualCardRequest;
import com.example.old.wc_bank_backend.entity.VirtualCardResponse;
import com.example.old.wc_bank_backend.repository.UserRepository;
import com.example.old.wc_bank_backend.service.VirtualCardService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    @GetMapping
    public List<UserCardsResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserCardsResponse(user.getUserId(), user.getUsername(), user.getOwnedCards()))
                .toList();
    }

    @GetMapping("{userId}")
    public ResponseEntity<UserCardsResponse> getUser(@PathVariable String userId) {
        return userRepository.findById(userId)
                .map(user -> ResponseEntity.ok(new UserCardsResponse(user.getUserId(), user.getUsername(), user.getOwnedCards())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("{userId}/virtual-card")
    public ResponseEntity<VirtualCardResponse> createVirtualCard(
            @PathVariable String userId, @RequestBody VirtualCardRequest request) {
        return virtualCardService.createVirtualCard(userId, request.parentCardId());
    }
}
