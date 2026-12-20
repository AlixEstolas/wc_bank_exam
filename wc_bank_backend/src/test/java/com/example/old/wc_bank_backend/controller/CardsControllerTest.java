package com.example.old.wc_bank_backend.controller;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardControls;
import com.example.old.wc_bank_backend.entity.User;
import com.example.old.wc_bank_backend.exception.CardNotFoundException;
import com.example.old.wc_bank_backend.repository.UserRepository;
import com.example.old.wc_bank_backend.service.CardService;
import com.example.old.wc_bank_backend.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardsController.class)
class CardsControllerTest {

    private static final String USER_ID = "user-1";
    private static final String OTHER_USER_ID = "user-2";
    private static final String CARD_ID = "4111111111111111";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CardService cardService;
    @MockitoBean
    TransactionService transactionService;
    @MockitoBean
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(
                User.builder().userId(USER_ID).username("Astrid Lindqvist")
                        .ownedCards(List.of(CARD_ID)).build()));
        when(userRepository.findById(OTHER_USER_ID)).thenReturn(Optional.of(
                User.builder().userId(OTHER_USER_ID).username("Bjorn Halvorsen")
                        .ownedCards(List.of("5555555555555555")).build()));
    }

    private static Card card() {
        return Card.builder()
                .cmsId("cms-123").cardId(CARD_ID).cardType("credit")
                .lock(false).online(true).overseas(true).atm(false)
                .perTransactionLimit(new BigDecimal("5000.00"))
                .build();
    }

    @Test
    void getCardReturnsStatusControlsAndCmsPendingHeaders() throws Exception {
        when(cardService.getCard(CARD_ID)).thenReturn(ResponseEntity.ok()
                .header("pendingLock", "true", "new value: true")
                .header("pendingOnline", "false", "")
                .body(card()));

        mockMvc.perform(get("/cards/{cardId}", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("pendingLock", "true", "new value: true"))
                .andExpect(header().stringValues("pendingOnline", "false", ""))
                .andExpect(jsonPath("$.cardId").value(CARD_ID))
                .andExpect(jsonPath("$.cardType").value("credit"))
                .andExpect(jsonPath("$.lock").value(false))
                .andExpect(jsonPath("$.online").value(true))
                .andExpect(jsonPath("$.overseas").value(true))
                .andExpect(jsonPath("$.atm").value(false))
                .andExpect(jsonPath("$.perTransactionLimit").value(5000.00));
    }

    @Test
    void getCardWithoutCustomerHeaderReturns400() throws Exception {
        mockMvc.perform(get("/cards/{cardId}", CARD_ID))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("X-Customer-Id header is required"));
        verifyNoInteractions(cardService);
    }

    @Test
    void getCardWithBlankCustomerHeaderReturns400() throws Exception {
        mockMvc.perform(get("/cards/{cardId}", CARD_ID).header("X-Customer-Id", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("X-Customer-Id header is required"));
        verifyNoInteractions(cardService);
    }

    @Test
    void getCardForUnknownCustomerReturns404WithoutCallingCms() throws Exception {
        mockMvc.perform(get("/cards/{cardId}", CARD_ID).header("X-Customer-Id", "missing-user"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(cardService);
    }

    @Test
    void getCardForAnotherCustomersCardReturns404WithoutCallingCms() throws Exception {
        mockMvc.perform(get("/cards/{cardId}", CARD_ID).header("X-Customer-Id", OTHER_USER_ID))
                .andExpect(status().isNotFound());
        verifyNoInteractions(cardService);
    }

    @Test
    void lockOwnCardReturns202WhenAcknowledged() throws Exception {
        when(cardService.lockCard(CARD_ID)).thenReturn(true);

        mockMvc.perform(post("/cards/{cardId}/lock", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isAccepted());
        verify(cardService).lockCard(CARD_ID);
    }

    @Test
    void lockReturns409WhenCmsReportsPendingOperation() throws Exception {
        when(cardService.lockCard(CARD_ID)).thenReturn(false);

        mockMvc.perform(post("/cards/{cardId}/lock", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isConflict());
    }

    @Test
    void lockReturns404WhenCardIsMissingAtCms() throws Exception {
        when(cardService.lockCard(CARD_ID)).thenThrow(new CardNotFoundException(CARD_ID));

        mockMvc.perform(post("/cards/{cardId}/lock", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void unlockOwnCardReturns202WhenAcknowledged() throws Exception {
        when(cardService.unlockCard(CARD_ID)).thenReturn(true);

        mockMvc.perform(post("/cards/{cardId}/unlock", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isAccepted());
        verify(cardService).unlockCard(CARD_ID);
    }

    @Test
    void unlockReturns409WhenCmsReportsPendingOperation() throws Exception {
        when(cardService.unlockCard(CARD_ID)).thenReturn(false);

        mockMvc.perform(post("/cards/{cardId}/unlock", CARD_ID).header("X-Customer-Id", USER_ID))
                .andExpect(status().isConflict());
    }

    @Test
    void updateControlsForwardsPartialPayloadAndReturns202() throws Exception {
        when(cardService.editCardControls(eq(CARD_ID), any(CardControls.class))).thenReturn(true);

        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":false}"))
                .andExpect(status().isAccepted());

        ArgumentCaptor<CardControls> captor = ArgumentCaptor.forClass(CardControls.class);
        verify(cardService).editCardControls(eq(CARD_ID), captor.capture());
        assertThat(captor.getValue().getOnline()).isFalse();
        assertThat(captor.getValue().getOverseas()).isNull();
        assertThat(captor.getValue().getAtm()).isNull();
        assertThat(captor.getValue().getPerTransactionLimit()).isNull();
    }

    @Test
    void updateControlsReturns409WhenCmsReportsPendingOperation() throws Exception {
        when(cardService.editCardControls(eq(CARD_ID), any(CardControls.class))).thenReturn(false);

        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atm\":false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateControlsReturns400WithMessageWhenLimitIsInvalid() throws Exception {
        when(cardService.editCardControls(eq(CARD_ID), any(CardControls.class)))
                .thenThrow(new IllegalArgumentException("perTransactionLimit must be between 100 and 1000000"));

        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perTransactionLimit\":50}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("perTransactionLimit must be between 100 and 1000000"));
    }

    @Test
    void updateControlsRejectsMalformedJsonWith400() throws Exception {
        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        verifyNoInteractions(cardService);
    }

    @Test
    void updateControlsRejectsUnknownKeysWith400() throws Exception {
        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":false,\"colour\":\"red\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        verifyNoInteractions(cardService);
    }

    @Test
    void updateControlsRejectsStringScalarsWith400() throws Exception {
        mockMvc.perform(put("/cards/{cardId}/controls", CARD_ID)
                        .header("X-Customer-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":\"true\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        verifyNoInteractions(cardService);
    }
}
