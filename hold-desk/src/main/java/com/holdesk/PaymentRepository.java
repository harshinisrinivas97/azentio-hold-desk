package com.holdesk;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;
@Repository
public class PaymentRepository {
 private final ConcurrentHashMap<String,Payment> payments = new ConcurrentHashMap<>();
 boolean insert(String id, Payment payment) { return payments.putIfAbsent(id,payment)==null; }
 Payment find(String id) { return payments.get(id); }
 List<Payment> all() { return List.copyOf(payments.values()); }
}
