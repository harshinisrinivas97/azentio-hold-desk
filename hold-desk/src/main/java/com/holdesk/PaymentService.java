package com.holdesk;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.holdesk.Models.*;
@Service
public class PaymentService {
 private final PaymentRepository repository;
 private final ScreeningService screening;
 public PaymentService(PaymentRepository repository, ScreeningService screening) { this.repository=repository; this.screening=screening; }
 public PaymentResponse create(PaymentRequest request) {
  Payment payment=new Payment(request,screening.screen(request.creditorName(),request.creditorCountry()));
  if (!repository.insert(request.paymentId(),payment)) throw new ApiException(HttpStatus.CONFLICT,"DUPLICATE_PAYMENT","Payment ID already exists");
  return payment.snapshot();
 }
 private Payment find(String id) {
  Payment payment=repository.find(id);
  if (payment==null) throw new ApiException(HttpStatus.NOT_FOUND,"PAYMENT_NOT_FOUND","Payment not found");
  return payment;
 }
 public PaymentResponse get(String id) { return find(id).snapshot(); }
 public List<PaymentResponse> list(PaymentStatus status) {
  return repository.all().stream().map(Payment::snapshot).filter(p -> status==null || p.status()==status)
   .sorted(Comparator.comparing(PaymentResponse::createdAt).reversed().thenComparing(PaymentResponse::paymentId)).toList();
 }
 public PaymentResponse review(String id,String analyst,ReviewRequest request) { return find(id).review(analyst,request); }
 public PaymentResponse release(String id,String analyst) { return find(id).release(analyst); }
 public List<AuditEntry> audit(String id) { return find(id).audit(); }
}
