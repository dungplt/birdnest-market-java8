package com.birdnest.market;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Entry point of the birdnest-market application. */
@SpringBootApplication
public class MarketApplication {

  /**
   * Starts the application.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    SpringApplication.run(MarketApplication.class, args);
  }
}
