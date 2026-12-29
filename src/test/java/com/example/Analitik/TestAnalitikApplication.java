package com.example.Analitik;

import org.springframework.boot.SpringApplication;

public class TestAnalitikApplication {

	public static void main(String[] args) {
		SpringApplication.from(AnalitikApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
