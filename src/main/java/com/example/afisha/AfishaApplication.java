package com.example.afisha;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AfishaApplication {

	public static void main(String[] args) {
		SpringApplication.run(AfishaApplication.class, args);
	}

}
