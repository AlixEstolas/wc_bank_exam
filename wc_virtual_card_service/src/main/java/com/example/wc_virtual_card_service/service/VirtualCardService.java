package com.example.wc_virtual_card_service.service;

import com.example.wc_virtual_card_service.entity.Card;
import com.example.wc_virtual_card_service.entity.User;
import com.example.wc_virtual_card_service.entity.VirtualCardResponse;
import com.example.wc_virtual_card_service.repository.CardRepository;
import com.example.wc_virtual_card_service.repository.UserRepository;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class VirtualCardService {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("MM/yy");

    @Resource
    UserRepository userRepository;
    @Resource
    CardRepository cardRepository;

    public ResponseEntity<VirtualCardResponse> createVirtualCard(String userId, String parentCardId) {
        if (parentCardId == null || parentCardId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        Optional<User> userOptional = userRepository.findById(userId);
        if (userOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        User user = userOptional.get();

        Card parentCard = cardRepository.findByCardId(parentCardId);
        if (parentCard == null || !ownsCard(user, parentCardId)) {
            return ResponseEntity.notFound().build();
        }

        String cardNumber = uniqueCardNumber(parentCard.getCardType());
        String cvv = String.format("%03d", ThreadLocalRandom.current().nextInt(1000));

        Card virtualCard = cardRepository.save(
                Card.builder()
                        .cmsId(UUID.randomUUID().toString())
                        .cardId(cardNumber)
                        .cardType(parentCard.getCardType())
                        .lock(parentCard.isLock())
                        .online(parentCard.isOnline())
                        .overseas(parentCard.isOverseas())
                        .atm(parentCard.isAtm())
                        .perTransactionLimit(parentCard.getPerTransactionLimit())
                        .parentCard(parentCardId)
                        .expiry(YearMonth.now().plusYears(3).format(EXPIRY_FORMAT))
                        .cardholderName(user.getUsername() == null ? null : user.getUsername().toUpperCase())
                        .build()
        );

        List<String> ownedCards = new ArrayList<>(
                Optional.ofNullable(user.getOwnedCards()).orElse(List.of()));
        ownedCards.add(virtualCard.getCardId());
        user.setOwnedCards(ownedCards);
        userRepository.save(user);

        return ResponseEntity.status(201).body(new VirtualCardResponse(
                virtualCard.getCmsId(),
                virtualCard.getCardId(),
                virtualCard.getCardType(),
                virtualCard.isLock(),
                virtualCard.isOnline(),
                virtualCard.isOverseas(),
                virtualCard.isAtm(),
                virtualCard.getPerTransactionLimit(),
                virtualCard.getParentCard(),
                virtualCard.getExpiry(),
                virtualCard.getCardholderName(),
                cvv));
    }

    private boolean ownsCard(User user, String cardId) {
        return user.getOwnedCards() != null && user.getOwnedCards().contains(cardId);
    }

    private String uniqueCardNumber(String cardType) {
        String cardNumber = CardNumberGenerator.generate(cardType);
        while (cardRepository.existsByCardId(cardNumber)) {
            cardNumber = CardNumberGenerator.generate(cardType);
        }
        return cardNumber;
    }
}
