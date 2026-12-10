package com.holdesk;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
@SpringBootApplication
@ConfigurationPropertiesScan
public class HoldDeskApplication {
 public static void main(String[] args) { SpringApplication.run(HoldDeskApplication.class,args); }
}
