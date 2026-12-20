package com.example.old.wc_bank_cms.config;

import com.example.old.wc_bank_cms.WcBankCmsApplication;
import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.FieldState;
import com.example.old.wc_bank_cms.entity.CardStatus;
import com.example.old.wc_bank_cms.service.CardService;
import com.example.old.wc_bank_cms.support.CmsTestData;
import com.example.old.wc_bank_cms.support.MutableClock;
import com.example.old.wc_bank_cms.support.MutableClockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Duration;

import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

class ChangeDelayConfigTest {

    @Test
    void configuredFortyFiveSecondDelayIsHonored() {
        try (ConfigurableApplicationContext context = start("--cms.change-effect-delay=45s")) {
            MongoTemplate mongoTemplate = context.getBean(MongoTemplate.class);
            CmsTestData data = new CmsTestData(mongoTemplate);
            data.wipe();
            data.seed();

            MutableClock clock = context.getBean(MutableClock.class);
            clock.set(CmsTestData.FIXED_NOW);
            CardService cardService = context.getBean(CardService.class);

            CardResponse pending = cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED);
            assertThat(pending.status().state()).isEqualTo(FieldState.PENDING);

            clock.advance(Duration.ofSeconds(45).minusNanos(1));
            assertThat(cardService.getCard(CMS_REF_1).status().state()).isEqualTo(FieldState.PENDING);

            clock.advance(Duration.ofNanos(1));
            CardResponse applied = cardService.getCard(CMS_REF_1);
            assertThat(applied.status().value()).isEqualTo(CardStatus.LOCKED);
            assertThat(applied.status().state()).isEqualTo(FieldState.APPLIED);
        }
    }

    @Test
    void delayAboveSixtySecondsFailsStartup() {
        Throwable thrown = catchThrowable(() -> start("--cms.change-effect-delay=61s").close());

        assertThat(thrown).isNotNull();
        assertThat(allMessages(thrown)).contains("cms.change-effect-delay").contains("60s");
    }

    @Test
    void nonPositiveDelayFailsStartup() {
        Throwable thrown = catchThrowable(() -> start("--cms.change-effect-delay=0s").close());

        assertThat(thrown).isNotNull();
        assertThat(allMessages(thrown)).contains("cms.change-effect-delay");
    }

    private static ConfigurableApplicationContext start(String... extraArgs) {
        String[] args = new String[extraArgs.length + 3];
        args[0] = "--spring.mongodb.database=wc_bank_cms_test";
        args[1] = "--cms.latency.min=10ms";
        args[2] = "--cms.latency.max=20ms";
        System.arraycopy(extraArgs, 0, args, 3, extraArgs.length);
        return new SpringApplicationBuilder(WcBankCmsApplication.class, MutableClockConfig.class)
                .web(WebApplicationType.NONE)
                .run(args);
    }

    private static String allMessages(Throwable thrown) {
        StringBuilder messages = new StringBuilder();
        Throwable current = thrown;
        while (current != null) {
            messages.append(current.getClass().getName()).append(": ").append(current.getMessage()).append('\n');
            current = current.getCause();
        }
        return messages.toString();
    }
}
