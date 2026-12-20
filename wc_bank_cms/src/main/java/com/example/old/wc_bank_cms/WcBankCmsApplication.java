package com.example.old.wc_bank_cms;

import com.example.old.wc_bank_cms.service.CardService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class WcBankCmsApplication {

	public static void main(String[] args) {
		SpringApplication.run(WcBankCmsApplication.class, args);
	}

	@Bean
	ApplicationRunner recoverPendingOperations(CardService cardService) {
		return args -> cardService.recoverPendingOperations();
	}

}
