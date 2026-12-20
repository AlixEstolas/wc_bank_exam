package com.example.old.wc_bank_backend;

import com.example.old.wc_bank_backend.service.CMSService;
import jakarta.annotation.Resource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Scanner;

@SpringBootApplication
public class WcBankBackendApplication {

	@Resource
	private static CMSService cmsService;
	public static void main(String[] args) {
		SpringApplication.run(WcBankBackendApplication.class, args);

		Scanner scanner = new Scanner(System.in);

		System.out.println("Enter card id: ");
		String cardId = scanner.nextLine();
		System.out.println(cmsService.getCard(cardId).toString());
	}

}
