package com.example.wc_virtual_card_service.controller;

import com.example.wc_virtual_card_service.entity.VirtualCardRequest;
import com.example.wc_virtual_card_service.entity.VirtualCardResponse;
import com.example.wc_virtual_card_service.service.VirtualCardService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("user")
public class VirtualCardController {

    @Resource
    VirtualCardService virtualCardService;

    @PostMapping("{userId}/virtual-card")
    public ResponseEntity<VirtualCardResponse> createVirtualCard(
            @PathVariable String userId,
            @RequestBody VirtualCardRequest request) {
        return virtualCardService.createVirtualCard(userId, request.parentCardId());
    }
}
