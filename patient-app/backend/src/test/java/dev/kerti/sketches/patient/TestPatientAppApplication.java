package dev.kerti.sketches.patient;

import org.springframework.boot.SpringApplication;

public class TestPatientAppApplication {

	public static void main(String[] args) {
		SpringApplication.from(PatientAppApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
