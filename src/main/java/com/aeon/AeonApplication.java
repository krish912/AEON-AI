package com.aeon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AeonApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(AeonApplication.class);

        // This forces Spring to look for a Servlet Web Server (Tomcat)
        app.setWebApplicationType(WebApplicationType.SERVLET);

        app.run(args);
    }
}