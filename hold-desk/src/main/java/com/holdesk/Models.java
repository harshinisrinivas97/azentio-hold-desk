package com.holdesk;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import jakarta.validation.constraints.*;
public final class Models {
 private Models() {}
 public enum PaymentStatus { CLEARED, HELD, HELD_CONFIRMED, RELEASED }
 public enum DecisionReason { SANCTIONS_NAME_MATCH, HIGH_RISK_COUNTRY, NO_MATCH }
 public enum ReviewDecision { APPROVE_RELEASE, CONFIRM_HOLD }
 public enum Outcome { ACCEPTED, REJECTED }
 public enum Action { SCREEN, REVIEW, CONFIRM_HOLD, RELEASE }
 public record PaymentRequest(@NotBlank String paymentId, @NotBlank String debtorAccount,
  @NotBlank String creditorName, @NotBlank String creditorCountry,
  @NotNull @Positive BigDecimal amount, @NotBlank String currency) {}
 public record ReviewRequest(@NotNull ReviewDecision decision, String note) {}
 public record SanctionsEntry(String name, List<String> aliases, String country, String listId) {}
 public record ScreeningDecision(PaymentStatus status, DecisionReason reason, String matchedListId) {}
 public record Review(String analystId, ReviewDecision decision, String note, Instant reviewedAt) {}
 public record AuditEntry(Instant timestamp, String analystId, Action action, PaymentStatus fromStatus,
  PaymentStatus toStatus, Outcome outcome, String reason, String note, String matchedListId) {}
 public record PaymentResponse(String paymentId, String debtorAccount, String creditorName,
  String creditorCountry, BigDecimal amount, String currency, PaymentStatus status,
  DecisionReason decisionReason, String matchedListId, Instant createdAt,
  String reviewedBy, ReviewDecision reviewDecision, String reviewNote, Instant reviewedAt,
  String releasedBy, Instant releasedAt) {}
}
