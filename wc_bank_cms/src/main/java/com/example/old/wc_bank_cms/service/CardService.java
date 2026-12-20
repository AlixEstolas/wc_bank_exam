package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.config.CmsProperties;
import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.ControlsChangeRequest;
import com.example.old.wc_bank_cms.dto.ControlsView;
import com.example.old.wc_bank_cms.dto.FieldState;
import com.example.old.wc_bank_cms.dto.FieldView;
import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.entity.CardStatus;
import com.example.old.wc_bank_cms.entity.ChangeState;
import com.example.old.wc_bank_cms.repository.CardChangeRepository;
import com.example.old.wc_bank_cms.repository.CardRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class CardService {

    private final CardRepository cardRepository;
    private final CardChangeRepository cardChangeRepository;
    private final CmsProperties properties;
    private final Clock clock;

    public CardService(CardRepository cardRepository, CardChangeRepository cardChangeRepository,
                       CmsProperties properties, Clock clock) {
        this.cardRepository = cardRepository;
        this.cardChangeRepository = cardChangeRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public synchronized CardResponse getCard(String cmsRef) {
        Card card = cardRepository.findById(cmsRef)
                .orElseThrow(() -> new CardNotFoundException(cmsRef));
        CardChange change = cardChangeRepository.findById(cmsRef).orElse(null);
        applyIfElapsed(card, change, Instant.now(clock));
        return compose(card, change);
    }

    public synchronized CardResponse submitStatusChange(String cmsRef, CardStatus newStatus) {
        Card card = cardRepository.findById(cmsRef)
                .orElseThrow(() -> new CardNotFoundException(cmsRef));
        CardChange existing = cardChangeRepository.findById(cmsRef).orElse(null);
        applyIfElapsed(card, existing, Instant.now(clock));

        CardChange newChange = new CardChange();
        newChange.setCmsRef(cmsRef);
        newChange.setStatus(newStatus);
        return acceptChange(card, existing, newChange);
    }

    public synchronized CardResponse submitControlsChange(String cmsRef, ControlsChangeRequest request) {
        Card card = cardRepository.findById(cmsRef)
                .orElseThrow(() -> new CardNotFoundException(cmsRef));
        validateControlsChange(request);
        CardChange existing = cardChangeRepository.findById(cmsRef).orElse(null);
        applyIfElapsed(card, existing, Instant.now(clock));

        CardChange newChange = new CardChange();
        newChange.setCmsRef(cmsRef);
        newChange.setOnline(request.online());
        newChange.setOverseas(request.overseas());
        newChange.setAtm(request.atm());
        newChange.setPerTransactionLimit(request.perTransactionLimit());
        return acceptChange(card, existing, newChange);
    }

    private static void validateControlsChange(ControlsChangeRequest request) {
        if (request == null || request.online() == null || request.overseas() == null
                || request.atm() == null || request.perTransactionLimit() == null) {
            throw new InvalidChangeException(
                    "online, overseas, atm and perTransactionLimit are all required");
        }
        BigDecimal limit = request.perTransactionLimit();
        if (limit.signum() < 0) {
            throw new InvalidChangeException("perTransactionLimit must not be negative");
        }
        if (limit.scale() > 2) {
            throw new InvalidChangeException("perTransactionLimit must have at most two decimal places");
        }
    }

    private void applyIfElapsed(Card card, CardChange change, Instant now) {
        if (change == null || change.getState() != ChangeState.PENDING) {
            return;
        }
        if (now.isBefore(change.getAcceptedAt().plus(properties.changeEffectDelay()))) {
            return;
        }
        if (change.getStatus() != null) {
            card.setStatus(change.getStatus());
        }
        if (change.getOnline() != null) {
            card.setOnline(change.getOnline());
        }
        if (change.getOverseas() != null) {
            card.setOverseas(change.getOverseas());
        }
        if (change.getAtm() != null) {
            card.setAtm(change.getAtm());
        }
        if (change.getPerTransactionLimit() != null) {
            card.setPerTransactionLimit(change.getPerTransactionLimit());
        }
        cardRepository.save(card);
        change.setState(ChangeState.APPLIED);
        cardChangeRepository.save(change);
    }

    private CardResponse acceptChange(Card card, CardChange existing, CardChange newChange) {
        if (existing != null && existing.getState() == ChangeState.PENDING) {
            throw new ChangePendingException(card.getCmsRef());
        }
        if (existing != null) {
            cardChangeRepository.delete(existing);
        }
        newChange.setState(ChangeState.PENDING);
        newChange.setAcceptedAt(Instant.now(clock));
        cardChangeRepository.save(newChange);
        return compose(card, newChange);
    }

    private CardResponse compose(Card card, CardChange change) {
        return new CardResponse(
                card.getCmsRef(),
                card.getAppCardId(),
                card.getCustomerId(),
                statusView(card, change),
                new ControlsView(
                        fieldView(card.isOnline(), change == null ? null : change.getOnline(), change),
                        fieldView(card.isOverseas(), change == null ? null : change.getOverseas(), change),
                        fieldView(card.isAtm(), change == null ? null : change.getAtm(), change),
                        fieldView(card.getPerTransactionLimit(),
                                change == null ? null : change.getPerTransactionLimit(), change)));
    }

    private static FieldView<CardStatus> statusView(Card card, CardChange change) {
        if (change != null && change.getStatus() != null) {
            return new FieldView<>(change.getStatus(), toFieldState(change.getState()));
        }
        return new FieldView<>(card.getStatus(), FieldState.NONE);
    }

    private static <T> FieldView<T> fieldView(T storedValue, T submittedValue, CardChange change) {
        if (change != null && submittedValue != null) {
            return new FieldView<>(submittedValue, toFieldState(change.getState()));
        }
        return new FieldView<>(storedValue, FieldState.NONE);
    }

    private static FieldState toFieldState(ChangeState state) {
        return switch (state) {
            case PENDING -> FieldState.PENDING;
            case APPLIED -> FieldState.APPLIED;
        };
    }
}
