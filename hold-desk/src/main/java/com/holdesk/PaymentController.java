package com.holdesk;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import static com.holdesk.Models.*;
@RestController
@RequestMapping("/api/payments")
public class PaymentController {
 private final PaymentService service;
 public PaymentController(PaymentService service) { this.service=service; }
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public PaymentResponse create(@Valid @RequestBody PaymentRequest request) { return service.create(request); }
 @GetMapping("/{id}") public PaymentResponse get(@PathVariable String id) { return service.get(id); }
 @GetMapping public List<PaymentResponse> list(@RequestParam(required=false) PaymentStatus status) { return service.list(status); }
 @PostMapping("/{id}/review") public PaymentResponse review(@PathVariable String id,@RequestHeader(value="X-Analyst-Id",required=false) String analyst,@Valid @RequestBody ReviewRequest request) { return service.review(id,analyst,request); }
 @PostMapping("/{id}/release") public PaymentResponse release(@PathVariable String id,@RequestHeader(value="X-Analyst-Id",required=false) String analyst) { return service.release(id,analyst); }
 @GetMapping("/{id}/audit") public List<AuditEntry> audit(@PathVariable String id) { return service.audit(id); }
}
