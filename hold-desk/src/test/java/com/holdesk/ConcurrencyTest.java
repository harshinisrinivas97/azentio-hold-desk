package com.holdesk;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.concurrent.*;
import static com.holdesk.Models.*;
import static org.assertj.core.api.Assertions.assertThat;
class ConcurrencyTest {
 private Payment payment() { return new Payment(new PaymentRequest("id","acc","name","IN",BigDecimal.ONE,"INR"),new ScreeningDecision(PaymentStatus.HELD,DecisionReason.SANCTIONS_NAME_MATCH,"SAN-001")); }
 @Test void atomicInsert() throws Exception {
  var repository=new PaymentRepository(); var pool=Executors.newFixedThreadPool(2);
  try { var gate=new CountDownLatch(1); Callable<Boolean> task=()->{gate.await();return repository.insert("id",payment());}; var a=pool.submit(task);var b=pool.submit(task);gate.countDown();assertThat(a.get(5,TimeUnit.SECONDS)).isNotEqualTo(b.get(5,TimeUnit.SECONDS));assertThat(repository.find("id").audit()).hasSize(1); } finally {pool.shutdownNow();}
 }
 @Test void onlyOneRelease() throws Exception {
  var payment=payment();payment.review("A",new ReviewRequest(ReviewDecision.APPROVE_RELEASE,null));var pool=Executors.newFixedThreadPool(2);
  try {var gate=new CountDownLatch(1); Callable<Boolean> task=()->{gate.await();try {payment.release("B");return true;}catch(ApiException e){return false;}};var a=pool.submit(task);var b=pool.submit(task);gate.countDown();assertThat(a.get(5,TimeUnit.SECONDS)).isNotEqualTo(b.get(5,TimeUnit.SECONDS));assertThat(payment.snapshot().status()).isEqualTo(PaymentStatus.RELEASED);assertThat(payment.audit()).hasSize(4); } finally {pool.shutdownNow();}
 }
}
