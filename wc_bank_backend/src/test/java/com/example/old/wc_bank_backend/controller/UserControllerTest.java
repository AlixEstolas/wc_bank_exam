package com.example.old.wc_bank_backend.controller;

import com.example.old.wc_bank_backend.entity.User;
import com.example.old.wc_bank_backend.entity.VirtualCardResponse;
import com.example.old.wc_bank_backend.repository.UserRepository;
import com.example.old.wc_bank_backend.service.VirtualCardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    private static final String USER_ID = "user-1";
    private static final String OTHER_USER_ID = "user-2";
    private static final String PARENT_CARD_ID = "4111111111111111";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UserRepository userRepository;
    @MockitoBean
    VirtualCardService virtualCardService;

    @BeforeEach
    void setUp() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(
                User.builder().userId(USER_ID).username("Astrid Lindqvist")
                        .ownedCards(List.of(PARENT_CARD_ID)).build()));
        when(userRepository.findById(OTHER_USER_ID)).thenReturn(Optional.of(
                User.builder().userId(OTHER_USER_ID).username("Bjorn Halvorsen")
                        .ownedCards(List.of("5555555555555555")).build()));
    }

    @Test
    void getUserWithMatchingHeaderReturnsUserAndOwnedCards() throws Exception {
        mockMvc.perform(get("/user/{userId}", USER_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID))
                .andExpect(jsonPath("$.username").value("Astrid Lindqvist"))
                .andExpect(jsonPath("$.ownedCards[0]").value(PARENT_CARD_ID));
    }

    @Test
    void getUserWithoutCustomerHeaderReturns400() throws Exception {
        mockMvc.perform(get("/user/{userId}", USER_ID))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("X-Customer-Id header is required"));
        verifyNoInteractions(userRepository, virtualCardService);
    }

    @Test
    void getUserWithBlankCustomerHeaderReturns400() throws Exception {
        mockMvc.perform(get("/user/{userId}", USER_ID).header("X-Customer-Id", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("X-Customer-Id header is required"));
        verifyNoInteractions(userRepository, virtualCardService);
    }

    @Test
    void getUserForAnotherCustomerReturns404() throws Exception {
        mockMvc.perform(get("/user/{userId}", USER_ID).header("X-Customer-Id", OTHER_USER_ID))
                .andExpect(status().isNotFound());
        verifyNoInteractions(userRepository, virtualCardService);
    }

    @Test
    void createVirtualCardWithMatchingHeaderReturns201() throws Exception {
        when(virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID)).thenReturn(
                ResponseEntity.status(201).body(new VirtualCardResponse(
                        "cms-virtual", "4000000000000002", "credit", false, true, true, false,
                        new BigDecimal("5000.00"), PARENT_CARD_ID, "12/29",
                        "ASTRID LINDQVIST", "123")));

        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cardId").value("4000000000000002"))
                .andExpect(jsonPath("$.cvv").value("123"));
    }

    @Test
    void createVirtualCardWithoutCustomerHeaderReturns400() throws Exception {
        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("X-Customer-Id header is required"));
        verifyNoInteractions(userRepository, virtualCardService);
    }

    @Test
    void createVirtualCardForAnotherUserReturns404() throws Exception {
        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .header("X-Customer-Id", OTHER_USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(userRepository, virtualCardService);
    }

    @Test
    void listUsersRemainsOpenWithoutHeaderAsTestHelper() throws Exception {
        when(userRepository.findAll()).thenReturn(List.of(
                User.builder().userId(USER_ID).username("Astrid Lindqvist")
                        .ownedCards(List.of(PARENT_CARD_ID)).build()));

        mockMvc.perform(get("/user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(USER_ID))
                .andExpect(jsonPath("$[0].username").value("Astrid Lindqvist"))
                .andExpect(jsonPath("$[0].ownedCards").doesNotExist());
    }
}
