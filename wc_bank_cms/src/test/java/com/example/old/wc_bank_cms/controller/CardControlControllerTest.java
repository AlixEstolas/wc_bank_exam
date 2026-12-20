package com.example.old.wc_bank_cms.controller;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardControls;
import com.example.old.wc_bank_cms.entity.ProcessingCache;
import com.example.old.wc_bank_cms.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardControlController.class)
@TestPropertySource(properties = {
        "cms.request-delay.min-seconds=0",
        "cms.request-delay.max-seconds=0"
})
class CardControlControllerTest {

    private static final String CMS_ID = "cms-123";
    private static final String CARD_ID = "4111111111111111";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CardService cardService;

    private static Card card() {
        return Card.builder()
                .cmsId(CMS_ID).cardId(CARD_ID).cardType("credit")
                .lock(false).online(true).overseas(true).atm(true)
                .perTransactionLimit(new BigDecimal("5000.00"))
                .build();
    }

    @Test
    void getCardReturnsStatusControlsAndAllPendingHeadersFalse() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.getProcessingCache(CMS_ID)).thenReturn(null);

        mockMvc.perform(get("/cms/card/cards/{cmsId}", CMS_ID))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("pendingLock", "false", ""))
                .andExpect(header().stringValues("pendingOnline", "false", ""))
                .andExpect(header().stringValues("pendingOverseas", "false", ""))
                .andExpect(header().stringValues("pendingAtm", "false", ""))
                .andExpect(header().stringValues("pendingLimit", "false", ""))
                .andExpect(jsonPath("$.cmsId").value(CMS_ID))
                .andExpect(jsonPath("$.cardId").value(CARD_ID))
                .andExpect(jsonPath("$.lock").value(false))
                .andExpect(jsonPath("$.online").value(true))
                .andExpect(jsonPath("$.perTransactionLimit").value(5000.00));
    }

    @Test
    void getCardReportsPendingOperationsWithTheirNewValues() throws Exception {
        ProcessingCache cache = new ProcessingCache();
        cache.setLock(true);
        cache.setLockOperation(true);
        cache.setOnline(false);
        cache.setOnlineOperation(true);
        cache.setPerTransactionLimit(new BigDecimal("2500.00"));
        cache.setLimitOperation(true);
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.getProcessingCache(CMS_ID)).thenReturn(cache);

        mockMvc.perform(get("/cms/card/cards/{cmsId}", CMS_ID))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("pendingLock", "true", "new value: true"))
                .andExpect(header().stringValues("pendingOnline", "true", "new value: false"))
                .andExpect(header().stringValues("pendingLimit", "true", "new value: 2500.00"))
                .andExpect(header().stringValues("pendingOverseas", "false", "new value: false"))
                .andExpect(header().stringValues("pendingAtm", "false", "new value: false"));
    }

    @Test
    void getCardForUnknownCmsIdReturns404WithoutPendingHeaders() throws Exception {
        when(cardService.getCard("missing")).thenReturn(null);

        mockMvc.perform(get("/cms/card/cards/{cmsId}", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Card not found"))
                .andExpect(header().doesNotExist("pendingLock"));
    }

    @Test
    void lockAcknowledgesWith202() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.lockCard(CMS_ID)).thenReturn(true);

        mockMvc.perform(post("/cms/card/cards/{cmsId}/lock", CMS_ID))
                .andExpect(status().isAccepted())
                .andExpect(content().string("Lock command received"));
    }

    @Test
    void lockReturns409WhileOperationIsPending() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.lockCard(CMS_ID)).thenReturn(false);

        mockMvc.perform(post("/cms/card/cards/{cmsId}/lock", CMS_ID))
                .andExpect(status().isConflict())
                .andExpect(content().string("A previous operation is still ongoing"));
    }

    @Test
    void lockOnUnknownCmsIdReturns404() throws Exception {
        when(cardService.getCard("missing")).thenReturn(null);

        mockMvc.perform(post("/cms/card/cards/{cmsId}/lock", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Card not found"));
    }

    @Test
    void unlockAcknowledgesWith202() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.unlockCard(CMS_ID)).thenReturn(true);

        mockMvc.perform(post("/cms/card/cards/{cmsId}/unlock", CMS_ID))
                .andExpect(status().isAccepted())
                .andExpect(content().string("unlock command received"));
    }

    @Test
    void unlockReturns409WhileOperationIsPending() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.unlockCard(CMS_ID)).thenReturn(false);

        mockMvc.perform(post("/cms/card/cards/{cmsId}/unlock", CMS_ID))
                .andExpect(status().isConflict())
                .andExpect(content().string("A previous operation is still ongoing"));
    }

    @Test
    void editControlsAcknowledgesWith202() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.editCardControls(eq(CMS_ID), any(CardControls.class))).thenReturn(true);

        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":false}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string("edit command received"));
    }

    @Test
    void editControlsReturns409WhileOperationIsPending() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.editCardControls(eq(CMS_ID), any(CardControls.class))).thenReturn(false);

        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":false}"))
                .andExpect(status().isConflict())
                .andExpect(content().string("A previous operation is still ongoing"));
    }

    @Test
    void editControlsOnUnknownCmsIdReturns404() throws Exception {
        when(cardService.getCard("missing")).thenReturn(null);

        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", "missing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Card not found"));
    }

    @Test
    void editControlsReturns400WithMessageWhenLimitIsInvalid() throws Exception {
        when(cardService.getCard(CMS_ID)).thenReturn(card());
        when(cardService.editCardControls(eq(CMS_ID), any(CardControls.class)))
                .thenThrow(new IllegalArgumentException("perTransactionLimit must be between 100 and 1000000"));

        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perTransactionLimit\":50}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("perTransactionLimit must be between 100 and 1000000"));
    }

    @Test
    void editControlsRejectsMalformedUnknownKeyAndStringScalarBodiesWith400() throws Exception {
        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":false,\"colour\":\"red\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        mockMvc.perform(put("/cms/card/cards/{cmsId}/controls", CMS_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"online\":\"true\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid request body"));
        verifyNoInteractions(cardService);
    }

    @Test
    void createTestCardReturnsNewCardId() throws Exception {
        when(cardService.createTestCard()).thenReturn(card());

        mockMvc.perform(post("/cms/card/createTestCard"))
                .andExpect(status().isOk())
                .andExpect(content().string(CARD_ID));
    }
}
