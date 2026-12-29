package com.example.Analitik;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AnalitikApplicationTests {

	@Test
	void contextLoads() {
	}

}
