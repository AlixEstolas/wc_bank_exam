package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.config.CmsProperties;
import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.ControlsChangeRequest;
import com.example.old.wc_bank_cms.entity.Atm;
import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.entity.Controls;
import com.example.old.wc_bank_cms.entity.Online;
import com.example.old.wc_bank_cms.entity.Overseas;
import com.example.old.wc_bank_cms.entity.PerTransactionLimit;
import com.example.old.wc_bank_cms.entity.Status;
import com.example.old.wc_bank_cms.repository.CardChangeRepository;
import com.example.old.wc_bank_cms.repository.CardRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class CardService {

    private static final String NONE = "NONE";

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

    public synchronized CardResponse submitStatusChange(String cmsRef, String newStatus) {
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
        newChange.setOnline(request.getOnline());
        newChange.setOverseas(request.getOverseas());
        newChange.setAtm(request.getAtm());
        newChange.setPerTransactionLimit(request.getPerTransactionLimit());
        return acceptChange(card, existing, newChange);
    }

    private static void validateControlsChange(ControlsChangeRequest request) {
        if (request == null || request.getOnline() == null || request.getOverseas() == null
                || request.getAtm() == null || request.getPerTransactionLimit() == null) {
            throw new InvalidChangeException(
                    "online, overseas, atm and perTransactionLimit are all required");
        }
        BigDecimal limit = request.getPerTransactionLimit();
        if (limit.signum() < 0) {
            throw new InvalidChangeException("perTransactionLimit must not be negative");
        }
        if (limit.scale() > 2) {
            throw new InvalidChangeException("perTransactionLimit must have at most two decimal places");
        }
    }

    private void applyIfElapsed(Card card, CardChange change, Instant now) {
        if (change == null || !"PENDING".equals(change.getState())) {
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
        change.setState("APPLIED");
        cardChangeRepository.save(change);
    }

    private CardResponse acceptChange(Card card, CardChange existing, CardChange newChange) {
        if (existing != null && "PENDING".equals(existing.getState())) {
            throw new ChangePendingException(card.getCmsRef());
        }
        if (existing != null) {
            cardChangeRepository.delete(existing);
        }
        newChange.setState("PENDING");
        newChange.setAcceptedAt(Instant.now(clock));
        cardChangeRepository.save(newChange);
        return compose(card, newChange);
    }

    private CardResponse compose(Card card, CardChange change) {
        CardResponse response = new CardResponse();
        response.setCmsRef(card.getCmsRef());
        response.setAppCardId(card.getAppCardId());
        response.setCustomerId(card.getCustomerId());
        response.setStatus(statusView(card, change));
        response.setControls(controlsView(card, change));
        return response;
    }

    private static Status statusView(Card card, CardChange change) {
        Status status = new Status();
        if (change != null && change.getStatus() != null) {
            status.setValue(change.getStatus());
            status.setState(change.getState());
        } else {
            status.setValue(card.getStatus());
            status.setState(NONE);
        }
        return status;
    }

    private static Controls controlsView(Card card, CardChange change) {
        Controls controls = new Controls();
        controls.setOnline(onlineView(card, change));
        controls.setOverseas(overseasView(card, change));
        controls.setAtm(atmView(card, change));
        controls.setPerTransactionLimit(perTransactionLimitView(card, change));
        return controls;
    }

    private static Online onlineView(Card card, CardChange change) {
        Online online = new Online();
        if (change != null && change.getOnline() != null) {
            online.setValue(change.getOnline());
            online.setState(change.getState());
        } else {
            online.setValue(card.isOnline());
            online.setState(NONE);
        }
        return online;
    }

    private static Overseas overseasView(Card card, CardChange change) {
        Overseas overseas = new Overseas();
        if (change != null && change.getOverseas() != null) {
            overseas.setValue(change.getOverseas());
            overseas.setState(change.getState());
        } else {
            overseas.setValue(card.isOverseas());
            overseas.setState(NONE);
        }
        return overseas;
    }

    private static Atm atmView(Card card, CardChange change) {
        Atm atm = new Atm();
        if (change != null && change.getAtm() != null) {
            atm.setValue(change.getAtm());
            atm.setState(change.getState());
        } else {
            atm.setValue(card.isAtm());
            atm.setState(NONE);
        }
        return atm;
    }

    private static PerTransactionLimit perTransactionLimitView(Card card, CardChange change) {
        PerTransactionLimit perTransactionLimit = new PerTransactionLimit();
        if (change != null && change.getPerTransactionLimit() != null) {
            perTransactionLimit.setValue(change.getPerTransactionLimit());
            perTransactionLimit.setState(change.getState());
        } else {
            perTransactionLimit.setValue(card.getPerTransactionLimit());
            perTransactionLimit.setState(NONE);
        }
        return perTransactionLimit;
    }
}
