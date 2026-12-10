package com.holdesk;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import static com.holdesk.Models.*;
@Service
public class ScreeningService {
 private final Map<String, SanctionsEntry> index;
 private final Set<String> highRiskCountries;
 public ScreeningService(ScreeningProperties properties, ResourceLoader resources, ObjectMapper mapper) throws IOException {
  Map<String, SanctionsEntry> entries = new HashMap<>();
  try (var stream = resources.getResource(properties.sanctionsFixturePath()).getInputStream()) {
   List<SanctionsEntry> fixture = mapper.readValue(stream, new TypeReference<List<SanctionsEntry>>() {});
   for (SanctionsEntry entry : fixture) {
    register(entries, entry.name(), entry);
    for (String alias : entry.aliases()) register(entries, alias, entry);
   }
  }
  index = Map.copyOf(entries);
  highRiskCountries = properties.highRiskCountries().stream().map(ScreeningService::country).collect(Collectors.toUnmodifiableSet());
 }
 private static void register(Map<String, SanctionsEntry> entries, String name, SanctionsEntry entry) {
  String key = normalize(name);
  if (key.isEmpty()) throw new IllegalArgumentException("Empty normalized sanctions name");
  SanctionsEntry previous = entries.putIfAbsent(key, entry);
  if (previous != null && !previous.listId().equals(entry.listId())) throw new IllegalArgumentException("Ambiguous sanctions fixture: " + key);
 }
 static String normalize(String name) { return name.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]", ""); }
 private static String country(String value) { return value.trim().toUpperCase(Locale.ROOT); }
 public ScreeningDecision screen(String name, String country) {
  SanctionsEntry match = index.get(normalize(name));
  if (match != null) return new ScreeningDecision(PaymentStatus.HELD, DecisionReason.SANCTIONS_NAME_MATCH, match.listId());
  if (highRiskCountries.contains(country(country))) return new ScreeningDecision(PaymentStatus.HELD, DecisionReason.HIGH_RISK_COUNTRY, null);
  return new ScreeningDecision(PaymentStatus.CLEARED, DecisionReason.NO_MATCH, null);
 }
}
