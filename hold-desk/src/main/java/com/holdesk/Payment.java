package com.holdesk;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import static com.holdesk.Models.*;
/** Aggregate: all mutable state and audit access share this payment's monitor. */
final class Payment {
 private final PaymentRequest request;
 private final ScreeningDecision screening;
 private final Instant createdAt = Instant.now();
 private final List<AuditEntry> audit = new ArrayList<>();
 private PaymentStatus status;
 private Review review;
 private String releasedBy;
 private Instant releasedAt;
 Payment(PaymentRequest request, ScreeningDecision screening) {
  this.request=request; this.screening=screening; this.status=screening.status();
  append("SYSTEM", Action.SCREEN, null, status, Outcome.ACCEPTED, screening.reason().name(), null, screening.matchedListId());
 }
 synchronized PaymentResponse snapshot() {
  return new PaymentResponse(request.paymentId(), request.debtorAccount(), request.creditorName(), request.creditorCountry(), request.amount(), request.currency(), status, screening.reason(), screening.matchedListId(), createdAt,
   review == null ? null : review.analystId(), review == null ? null : review.decision(), review == null ? null : review.note(), review == null ? null : review.reviewedAt(), releasedBy, releasedAt);
 }
 synchronized List<AuditEntry> audit() { return List.copyOf(audit); }
 synchronized PaymentResponse review(String analyst, ReviewRequest input) {
  Action action = input.decision()==ReviewDecision.CONFIRM_HOLD ? Action.CONFIRM_HOLD : Action.REVIEW;
  analyst = validateAnalyst(analyst, action);
  if (status != PaymentStatus.HELD || review != null) throw reject(analyst, action, HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION", "Payment must be held and not previously reviewed");
  PaymentStatus before=status;
  review=new Review(analyst,input.decision(),input.note(),Instant.now());
  if (input.decision()==ReviewDecision.CONFIRM_HOLD) status=PaymentStatus.HELD_CONFIRMED;
  append(analyst,action,before,status,Outcome.ACCEPTED,input.decision().name(),input.note(),null);
  return snapshot();
 }
 synchronized PaymentResponse release(String analyst) {
  analyst=validateAnalyst(analyst,Action.RELEASE);
  if (status != PaymentStatus.HELD) throw reject(analyst,Action.RELEASE,HttpStatus.CONFLICT,"INVALID_STATE_TRANSITION","Payment is not held");
  if (review == null || review.decision()!=ReviewDecision.APPROVE_RELEASE) throw reject(analyst,Action.RELEASE,HttpStatus.CONFLICT,"REVIEW_REQUIRED","Prior approval is required");
  if (review.analystId().equals(analyst)) throw reject(analyst,Action.RELEASE,HttpStatus.FORBIDDEN,"SAME_ANALYST_RELEASE","Releasing analyst must differ from reviewing analyst");
  status=PaymentStatus.RELEASED; releasedBy=analyst; releasedAt=Instant.now();
  append(analyst,Action.RELEASE,PaymentStatus.HELD,status,Outcome.ACCEPTED,null,null,null);
  return snapshot();
 }
 private String validateAnalyst(String analyst, Action action) {
  if (analyst == null || analyst.isBlank()) throw reject(null,action,HttpStatus.BAD_REQUEST,"MISSING_ANALYST_ID","X-Analyst-Id is required");
  return analyst.trim();
 }
 private ApiException reject(String analyst, Action action, HttpStatus http, String code, String message) {
  append(analyst,action,status,status,Outcome.REJECTED,code,null,null);
  return new ApiException(http,code,message);
 }
 private void append(String analyst, Action action, PaymentStatus from, PaymentStatus to, Outcome outcome, String reason, String note, String listId) {
  Instant now=Instant.now();
  if (!audit.isEmpty() && now.isBefore(audit.get(audit.size()-1).timestamp())) now=audit.get(audit.size()-1).timestamp();
  audit.add(new AuditEntry(now,analyst,action,from,to,outcome,reason,note,listId));
 }
}
