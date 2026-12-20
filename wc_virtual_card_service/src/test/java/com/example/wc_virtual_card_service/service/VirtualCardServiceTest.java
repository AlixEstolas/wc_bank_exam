package com.example.wc_virtual_card_service.service;

import com.example.wc_virtual_card_service.entity.Card;
import com.example.wc_virtual_card_service.entity.User;
import com.example.wc_virtual_card_service.entity.VirtualCardResponse;
import com.example.wc_virtual_card_service.repository.CardRepository;
import com.example.wc_virtual_card_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VirtualCardServiceTest {

    private static final String USER_ID = "user-1";
    private static final String PARENT_CARD_ID = "4111111111111111";

    private UserRepository userRepository;
    private CardRepository cardRepository;
    private VirtualCardService virtualCardService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        cardRepository = mock(CardRepository.class);
        virtualCardService = new VirtualCardService();
        virtualCardService.userRepository = userRepository;
        virtualCardService.cardRepository = cardRepository;
    }

    @Test
    void blankParentCardIdReturns400() {
        assertThat(virtualCardService.createVirtualCard(USER_ID, null).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(virtualCardService.createVirtualCard(USER_ID, "  ").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(userRepository, cardRepository);
    }

    @Test
    void unknownUserReturns404() {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThat(virtualCardService.createVirtualCard("missing", PARENT_CARD_ID).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(cardRepository);
    }

    @Test
    void missingOrForeignParentCardReturns404() {
        User user = User.builder().userId(USER_ID).username("Astrid Lindqvist")
                .ownedCards(new ArrayList<>(List.of(PARENT_CARD_ID))).build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(cardRepository.findByCardId(PARENT_CARD_ID)).thenReturn(null);

        assertThat(virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        Card foreignParent = Card.builder().cmsId("cms-other").cardId("5555555555555555").cardType("credit").build();
        when(cardRepository.findByCardId("5555555555555555")).thenReturn(foreignParent);

        assertThat(virtualCardService.createVirtualCard(USER_ID, "5555555555555555").getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(cardRepository, org.mockito.Mockito.never()).save(any(Card.class));
    }

    @Test
    void createsVirtualCardCopiedFromParentAndReturnsCvvOnlyInResponse() {
        User user = User.builder().userId(USER_ID).username("Astrid Lindqvist")
                .ownedCards(new ArrayList<>(List.of(PARENT_CARD_ID))).build();
        Card parent = Card.builder()
                .cmsId("cms-parent").cardId(PARENT_CARD_ID).cardType("credit")
                .lock(true).online(true).overseas(false).atm(true)
                .perTransactionLimit(new BigDecimal("2500.00"))
                .build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(cardRepository.findByCardId(PARENT_CARD_ID)).thenReturn(parent);
        when(cardRepository.existsByCardId(anyString())).thenReturn(false);
        when(cardRepository.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<VirtualCardResponse> response =
                virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        VirtualCardResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.cardType()).isEqualTo("credit");
        assertThat(body.lock()).isTrue();
        assertThat(body.online()).isTrue();
        assertThat(body.overseas()).isFalse();
        assertThat(body.atm()).isTrue();
        assertThat(body.perTransactionLimit()).isEqualByComparingTo("2500.00");
        assertThat(body.parentCard()).isEqualTo(PARENT_CARD_ID);
        assertThat(body.cardholderName()).isEqualTo("ASTRID LINDQVIST");
        assertThat(body.expiry())
                .isEqualTo(YearMonth.now().plusYears(3).format(DateTimeFormatter.ofPattern("MM/yy")));
        assertThat(body.cvv()).matches("\\d{3}");
        assertThat(body.cmsId()).isNotBlank().isNotEqualTo("cms-parent");
        assertThat(body.cardId()).hasSize(16).startsWith("5").isNotEqualTo(PARENT_CARD_ID);

        ArgumentCaptor<Card> savedCard = ArgumentCaptor.forClass(Card.class);
        verify(cardRepository).save(savedCard.capture());
        assertThat(savedCard.getValue().getCmsId()).isEqualTo(body.cmsId());
        assertThat(savedCard.getValue().getCardId()).isEqualTo(body.cardId());
        assertThat(savedCard.getValue().isLock()).isTrue();
        assertThat(savedCard.getValue().getParentCard()).isEqualTo(PARENT_CARD_ID);
        assertThat(Arrays.stream(Card.class.getDeclaredFields()).map(Field::getName))
                .doesNotContain("cvv");

        verify(userRepository).save(user);
        assertThat(user.getOwnedCards()).containsExactly(PARENT_CARD_ID, body.cardId());
    }
}
