package com.example.old.wc_bank_cms.service.fake_service;

import com.example.old.wc_bank_cms.entity.fake_entities.CardTransaction;
import com.example.old.wc_bank_cms.entity.fake_entities.InstallmentOption;
import com.example.old.wc_bank_cms.entity.fake_entities.InstallmentOptionsResponse;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.repository.fake_repository.CardTransactionRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
public class InstallmentService {

    private static final List<InstallmentOption> OPTIONS = List.of(
            new InstallmentOption(3, new BigDecimal("1.50")),
            new InstallmentOption(6, new BigDecimal("2.00")),
            new InstallmentOption(9, new BigDecimal("2.50")),
            new InstallmentOption(12, new BigDecimal("3.00"))
    );

    @Resource
    CardControlsRepository cardControlsRepository;
    @Resource
    CardTransactionRepository cardTransactionRepository;

    public InstallmentOptionsResponse getOptions(String cmsId, String transactionId) {
        if (!cardControlsRepository.existsById(cmsId)) return null;

        CardTransaction transaction = cardTransactionRepository.findById(transactionId).orElse(null);
        if (Objects.isNull(transaction) || !cmsId.equals(transaction.getCmsId())) return null;

        return new InstallmentOptionsResponse(transaction.getTransactionId(), transaction.getAmount(), OPTIONS);
    }
}
