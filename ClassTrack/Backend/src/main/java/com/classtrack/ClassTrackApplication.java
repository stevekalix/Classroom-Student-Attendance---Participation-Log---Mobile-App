package com.classtrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class ClassTrackApplication {
  public static void main(String[] args) {
    SpringApplication.run(ClassTrackApplication.class, args);
  }
}
