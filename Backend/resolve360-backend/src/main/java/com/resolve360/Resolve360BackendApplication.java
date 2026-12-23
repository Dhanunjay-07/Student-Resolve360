package com.resolve360;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class Resolve360BackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(Resolve360BackendApplication.class, args);
	}

}
