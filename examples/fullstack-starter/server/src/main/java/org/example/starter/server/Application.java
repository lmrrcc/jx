package org.example.starter.server;

import org.example.starter.contract.GreetingApiSpring;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(GreetingApiSpring.class)
public class Application {
    public static void main(String[] arguments) { SpringApplication.run(Application.class, arguments); }
}
