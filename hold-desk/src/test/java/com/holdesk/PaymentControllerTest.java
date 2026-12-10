package com.holdesk;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentControllerTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper mapper;
 private ResultActions create(String id,String name,String country) throws Exception {
  return mvc.perform(post("/api/payments").contentType("application/json").content(mapper.writeValueAsString(Map.of("paymentId",id,"debtorAccount","ACC-1","creditorName",name,"creditorCountry",country,"amount",100,"currency","INR"))));
 }
 private void held(String id) throws Exception { create(id,"Orion Trading Ltd","IN").andExpect(status().isCreated()); }
 private ResultActions review(String id,String analyst,String decision) throws Exception {
  var request=post("/api/payments/{id}/review",id).contentType("application/json").content(mapper.writeValueAsString(Map.of("decision",decision,"note","Synthetic review")));
  if (analyst!=null) request.header("X-Analyst-Id",analyst);
  return mvc.perform(request);
 }
 private ResultActions release(String id,String analyst) throws Exception {
  var request=post("/api/payments/{id}/release",id);
  if (analyst!=null) request.header("X-Analyst-Id",analyst);
  return mvc.perform(request);
 }
 @Test void exactMatch() throws Exception { create("exact","Orion Trading Ltd","IN").andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("HELD")).andExpect(jsonPath("$.decisionReason").value("SANCTIONS_NAME_MATCH")).andExpect(jsonPath("$.matchedListId").value("SAN-001")); }
 @Test void aliasMatch() throws Exception { create("alias","  ORION, Trade!! ","IN").andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("HELD")).andExpect(jsonPath("$.matchedListId").value("SAN-001")); }
 @Test void highRisk() throws Exception { create("risk","Clean Example","XZ").andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("HELD")).andExpect(jsonPath("$.decisionReason").value("HIGH_RISK_COUNTRY")); }
 @Test void clean() throws Exception { create("clean","Clean Example","IN").andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("CLEARED")); }
 @Test void precedence() throws Exception { create("precedence","Orion Trade","XZ").andExpect(jsonPath("$.decisionReason").value("SANCTIONS_NAME_MATCH")); }
 @Test void duplicate() throws Exception { held("duplicate"); create("duplicate","Clean Example","IN").andExpect(status().isConflict()); mvc.perform(get("/api/payments/duplicate/audit")).andExpect(jsonPath("$.length()").value(1)); }
 @Test void queue() throws Exception {
  held("queue-first"); held("queue-second"); create("queue-clean","Clean Example","IN");
  var result=mvc.perform(get("/api/payments").param("status","HELD")).andExpect(status().isOk()).andReturn();
  var rows=mapper.readTree(result.getResponse().getContentAsString());
  java.time.Instant previous=java.time.Instant.MAX; int first=-1,second=-1;
  for(int i=0;i<rows.size();i++) { var row=rows.get(i); assertThat(row.get("status").asText()).isEqualTo("HELD"); var time=java.time.Instant.parse(row.get("createdAt").asText()); assertThat(time).isBeforeOrEqualTo(previous); previous=time; if(row.get("paymentId").asText().equals("queue-first")) first=i; if(row.get("paymentId").asText().equals("queue-second")) second=i; }
  assertThat(first).isGreaterThanOrEqualTo(0); assertThat(second).isGreaterThanOrEqualTo(0);
 }
 @Test void missingField() throws Exception { mvc.perform(post("/api/payments").contentType("application/json").content("{}" )).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED")).andExpect(jsonPath("$.fieldErrors.paymentId").exists()); }
 @Test void malformed() throws Exception { mvc.perform(post("/api/payments").contentType("application/json").content("{")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST")); }
 @Test void retrieval() throws Exception { held("retrieve"); mvc.perform(get("/api/payments/retrieve")).andExpect(status().isOk()).andExpect(jsonPath("$.paymentId").value("retrieve")); mvc.perform(get("/api/payments/unknown")).andExpect(status().isNotFound()); }
 @Test void successfulRelease() throws Exception { held("success"); review("success","A","APPROVE_RELEASE").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("HELD")); release("success","B").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RELEASED")).andExpect(jsonPath("$.releasedBy").value("B")).andExpect(jsonPath("$.releasedAt").exists()); }
 @Test void sameAnalystAndAudit() throws Exception {
  held("same"); review("same","A","APPROVE_RELEASE").andExpect(status().isOk()); release("same","A").andExpect(status().isForbidden()); mvc.perform(get("/api/payments/same")).andExpect(jsonPath("$.status").value("HELD"));
  var result=mvc.perform(get("/api/payments/same/audit")).andExpect(jsonPath("$.length()").value(3)).andExpect(jsonPath("$[2].outcome").value("REJECTED")).andExpect(jsonPath("$[2].fromStatus").value("HELD")).andExpect(jsonPath("$[2].toStatus").value("HELD")).andReturn();
  var rows=mapper.readTree(result.getResponse().getContentAsString()); java.time.Instant previous=java.time.Instant.MIN;
  for(var row:rows) { var time=java.time.Instant.parse(row.get("timestamp").asText()); assertThat(time).isAfterOrEqualTo(previous); previous=time; }
 }
 @Test void noReview() throws Exception { held("no-review"); release("no-review","B").andExpect(status().isConflict()); }
 @Test void confirmHold() throws Exception { held("confirm"); review("confirm","A","CONFIRM_HOLD").andExpect(jsonPath("$.status").value("HELD_CONFIRMED")); release("confirm","B").andExpect(status().isConflict()); }
 @Test void missingAnalyst() throws Exception { held("missing-analyst"); review("missing-analyst",null,"APPROVE_RELEASE").andExpect(status().isBadRequest()); release("missing-analyst",null).andExpect(status().isBadRequest()); }
 @Test void clearedCannotBeReviewed() throws Exception { create("cleared-review","Clean Example","IN"); review("cleared-review","A","APPROVE_RELEASE").andExpect(status().isConflict()); }
 @Test void repeatReviewAndRelease() throws Exception { held("repeat"); review("repeat","A","APPROVE_RELEASE").andExpect(status().isOk()); review("repeat","B","APPROVE_RELEASE").andExpect(status().isConflict()); release("repeat","B").andExpect(status().isOk()); release("repeat","C").andExpect(status().isConflict()); }
 @Test void unknownWorkflow() throws Exception { review("unknown","A","APPROVE_RELEASE").andExpect(status().isNotFound()); release("unknown","B").andExpect(status().isNotFound()); mvc.perform(get("/api/payments/unknown/audit")).andExpect(status().isNotFound()); }
}
