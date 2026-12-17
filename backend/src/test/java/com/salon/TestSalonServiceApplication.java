package com.salon;

import org.springframework.boot.SpringApplication;

public class TestSalonServiceApplication {

	public static void main(String[] args) {
		SpringApplication.from(SalonServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
