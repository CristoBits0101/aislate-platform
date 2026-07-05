package com.aislate.learning;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Learning microservice: decks of flashcards scheduled with the SuperMemo-2
 * spaced-repetition algorithm.
 *
 * <p>Scheduling is enabled for the transactional outbox relay.</p>
 */
@SpringBootApplication
@EnableScheduling
public class LearningServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(LearningServiceApplication.class, args);
    }
}
