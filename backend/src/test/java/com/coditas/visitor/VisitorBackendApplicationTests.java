package com.coditas.visitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import com.coditas.visitor.interview.InterviewRepository;
import com.coditas.visitor.visit.OverdueMonitor;
import com.jayway.jsonpath.JsonPath;

/** End-to-end flow: TA schedules -> reception checks in with photo -> overrun alerts -> check-out. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VisitorBackendApplicationTests {

    @Autowired MockMvc mvc;
    @Autowired OverdueMonitor monitor;
    @Autowired InterviewRepository interviewRepository;

    @Test
    void fullInterviewVisitFlow() throws Exception {
        String ta = login("ta@company.com");
        String reception = login("reception@company.com");
        String interviewer = login("interviewer@company.com");

        // --- security basics
        mvc.perform(get("/api/interviews")).andExpect(status().isUnauthorized());
        mvc.perform(auth(post("/api/candidates"), reception).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"X\",\"email\":\"x@example.com\"}"))
                .andExpect(status().isForbidden());

        // --- TA: job role with allotted time, interviewer, candidate
        String roles = body(mvc.perform(auth(get("/api/job-roles"), ta)).andExpect(status().isOk()));
        Integer javaRoleId = JsonPath.<List<Integer>>read(roles, "$[?(@.title=='Java Developer')].id").getFirst();

        mvc.perform(auth(post("/api/job-roles"), ta).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Data Engineer\",\"department\":\"Engineering\",\"slotMinutes\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.slotMinutes").exists());

        String users = body(mvc.perform(auth(get("/api/users?role=INTERVIEWER"), ta)).andExpect(status().isOk()));
        Integer interviewerId = JsonPath.read(users, "$[0].id");

        String candidate = body(mvc.perform(auth(post("/api/candidates"), ta).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Asha Verma\",\"email\":\"Asha@Example.com\",\"phone\":\"+91 9876543210\"}"))
                .andExpect(status().isCreated()));
        Integer candidateId = JsonPath.read(candidate, "$.id");

        // --- TA schedules the interview (end time = start + role slot of 90 minutes)
        Instant start = Instant.now();
        String scheduleBody = """
                {"candidateId":%d,"jobRoleId":%d,"interviewerId":%d,"scheduledStart":"%s","location":"Meeting room 2"}
                """.formatted(candidateId, javaRoleId, interviewerId, start);
        String interview = body(mvc.perform(auth(post("/api/interviews"), ta).contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.jobRole.slotMinutes").value(90)));
        String code = JsonPath.read(interview, "$.code");
        Integer interviewId = JsonPath.read(interview, "$.id");
        assertThat(code).matches("INT-\\d{4}-\\d{5}");

        // same interviewer, overlapping slot -> conflict
        mvc.perform(auth(post("/api/interviews"), ta).contentType(MediaType.APPLICATION_JSON).content(scheduleBody))
                .andExpect(status().isConflict());

        // --- Candidate access (no login)
        String token = interviewRepository.findById(interviewId.longValue()).orElseThrow().getAccessToken();
        mvc.perform(get("/api/public/interviews/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.jobRoleTitle").value("Java Developer"));
        mvc.perform(post("/api/public/interviews/lookup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"email\":\"asha@example.com\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/public/interviews/lookup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"email\":\"someone@else.com\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/public/interviews/" + token + "/qr"))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG));

        // --- Reception looks up and checks in with photo; 5 minute allotment
        mvc.perform(auth(get("/api/interviews/code/" + code.toLowerCase()), reception)).andExpect(status().isOk());
        MockMultipartFile photo = new MockMultipartFile("photo", "photo.jpg", "image/jpeg", new byte[] {1, 2, 3, 4});
        mvc.perform(auth(multipart("/api/visits/check-in").file(photo), reception)
                        .param("interviewCode", code).param("photoConsent", "false"))
                .andExpect(status().isBadRequest());
        String visit = body(mvc.perform(auth(multipart("/api/visits/check-in").file(photo), reception)
                        .param("interviewCode", code)
                        .param("photoConsent", "true")
                        .param("idProofType", "Aadhaar")
                        .param("allottedMinutes", "5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.allottedMinutes").value(5)));
        Integer visitId = JsonPath.read(visit, "$.id");

        mvc.perform(auth(multipart("/api/visits/check-in").file(photo), reception)
                        .param("interviewCode", code).param("photoConsent", "true"))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/visits/active"), reception)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].interviewCode").value(code));
        mvc.perform(auth(get("/api/visits/" + visitId + "/photo"), interviewer))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG));

        // --- Time runs out -> OVERDUE + interviewer alerted; reminders every 10 minutes
        Instant now = Instant.now();
        assertThat(monitor.run(now.plus(Duration.ofMinutes(10)))).isEqualTo(1);
        assertThat(monitor.run(now.plus(Duration.ofMinutes(11)))).isZero();
        assertThat(monitor.run(now.plus(Duration.ofMinutes(21)))).isEqualTo(1);

        mvc.perform(auth(get("/api/interviews/" + interviewId), ta)).andExpect(jsonPath("$.status").value("OVERDUE"));
        mvc.perform(auth(get("/api/notifications?unreadOnly=true"), interviewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.type=='OVERDUE')]").isNotEmpty())
                .andExpect(jsonPath("$.items[?(@.type=='REMINDER')]").isNotEmpty());
        mvc.perform(auth(get("/api/notifications"), reception))
                .andExpect(jsonPath("$.items[?(@.type=='OVERDUE')]").isNotEmpty());

        // --- Interviewer acknowledges; cannot check out (reception only)
        mvc.perform(auth(post("/api/visits/" + visitId + "/acknowledge"), interviewer)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/visits/" + visitId + "/acknowledge"), reception)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/visits/" + visitId + "/check-out"), interviewer)).andExpect(status().isForbidden());

        // --- Reception checks out; then corrects times manually
        mvc.perform(auth(post("/api/visits/" + visitId + "/check-out"), reception))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.checkOutTime").exists());
        mvc.perform(auth(post("/api/visits/" + visitId + "/check-out"), reception)).andExpect(status().isConflict());

        Instant in = Instant.now().minus(Duration.ofMinutes(1));
        mvc.perform(auth(put("/api/visits/" + visitId + "/times"), reception).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checkInTime\":\"" + in + "\",\"checkOutTime\":\"" + in.minusSeconds(60) + "\"}"))
                .andExpect(status().isBadRequest());

        // --- Dashboard + history
        mvc.perform(auth(get("/api/interviews/summary"), ta)).andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(1));
        mvc.perform(auth(get("/api/visits"), ta)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].checkedOutBy").value("Front Desk"));

        // --- Interviewer sees only own interviews
        mvc.perform(auth(get("/api/interviews"), interviewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value(code));
    }

    private String login(String email) throws Exception {
        String res = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk()));
        return JsonPath.read(res, "$.token");
    }

    private static <T extends AbstractMockHttpServletRequestBuilder<?>> T auth(T builder, String token) {
        builder.header("Authorization", "Bearer " + token);
        return builder;
    }

    private static String body(org.springframework.test.web.servlet.ResultActions actions) throws Exception {
        return actions.andReturn().getResponse().getContentAsString();
    }
}
