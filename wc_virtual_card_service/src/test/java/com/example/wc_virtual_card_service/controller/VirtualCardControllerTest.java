package com.example.wc_virtual_card_service.controller;

import com.example.wc_virtual_card_service.entity.VirtualCardResponse;
import com.example.wc_virtual_card_service.service.VirtualCardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VirtualCardController.class)
class VirtualCardControllerTest {

    private static final String USER_ID = "user-1";
    private static final String PARENT_CARD_ID = "4111111111111111";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    VirtualCardService virtualCardService;

    @Test
    void createVirtualCardReturns201WithBody() throws Exception {
        when(virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID)).thenReturn(
                ResponseEntity.status(201).body(new VirtualCardResponse(
                        "cms-virtual", "4000000000000002", "credit", false, true, true, false,
                        new BigDecimal("5000.00"), PARENT_CARD_ID, "12/29",
                        "ASTRID LINDQVIST", "123")));

        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cardId").value("4000000000000002"))
                .andExpect(jsonPath("$.cvv").value("123"));
    }

    @Test
    void createVirtualCardReturns400WhenServiceRejectsBlankParent() throws Exception {
        when(virtualCardService.createVirtualCard(USER_ID, " ")).thenReturn(ResponseEntity.badRequest().build());

        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createVirtualCardReturns404WhenServiceFindsNoUserOrParent() throws Exception {
        when(virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID)).thenReturn(ResponseEntity.notFound().build());

        mockMvc.perform(post("/user/{userId}/virtual-card", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andExpect(status().isNotFound());
    }
}
