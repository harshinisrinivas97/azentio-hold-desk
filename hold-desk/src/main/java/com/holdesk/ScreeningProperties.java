package com.holdesk;
import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.Set;
@ConfigurationProperties("screening")
public record ScreeningProperties(String sanctionsFixturePath, Set<String> highRiskCountries) {}
