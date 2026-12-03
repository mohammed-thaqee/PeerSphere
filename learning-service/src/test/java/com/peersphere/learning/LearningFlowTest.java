package com.peersphere.learning;

import com.jayway.jsonpath.JsonPath;
import com.peersphere.learning.event.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(LearningFlowTest.TestClockConfig.class)
class LearningFlowTest {

    private static final String SUBJECT = "00000000-0000-0000-0000-000000000001";

    /** A clock the tests can move forward. */
    static class MovableClock extends Clock {
        private Instant now = Instant.parse("2030-01-01T10:00:00Z");

        void advance(Duration by) { now = now.plus(by); }

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        MovableClock testClock() {
            return new MovableClock();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MovableClock clock;
    @Autowired
    private OutboxRepository outbox;

    @Test
    void acceptingAnAnswerRecordsExactlyOneEvent() throws Exception {
        UUID asker = UUID.randomUUID();
        UUID helper = UUID.randomUUID();
        String question = createQuestion(asker);
        String answer = createAnswer(helper, question);

        call(helper, post("/api/answers/" + answer + "/accept")).andExpect(status().isForbidden());
        call(asker, post("/api/answers/" + answer + "/accept")).andExpect(status().isNoContent());
        call(asker, post("/api/answers/" + answer + "/accept")).andExpect(status().isNoContent());

        assertEquals(1, outbox.findAll().stream()
                .filter(e -> e.getAggregateId().toString().equals(answer)).count());
        call(asker, get("/api/questions/" + question))
                .andExpect(jsonPath("$.question.solved").value(true))
                .andExpect(jsonPath("$.answers[0].accepted").value(true));

        String second = createAnswer(UUID.randomUUID(), question);
        call(asker, post("/api/answers/" + second + "/accept")).andExpect(status().isConflict());
    }

    @Test
    void ownAnswerCannotBeAccepted() throws Exception {
        UUID asker = UUID.randomUUID();
        String answer = createAnswer(asker, createQuestion(asker));
        call(asker, post("/api/answers/" + answer + "/accept")).andExpect(status().isBadRequest());
    }

    @Test
    void questionAuthorCannotAnswerOwnQuestion() throws Exception {
        UUID asker = UUID.randomUUID();
        String question = createQuestion(asker);

        call(asker, post("/api/questions/" + question + "/answers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"My own answer\"}"))
                .andExpect(status().isForbidden());
    }
    @Test
    void repeatedUpvotesCountOnce() throws Exception {
        UUID author = UUID.randomUUID();
        UUID voter = UUID.randomUUID();
        String question = createQuestion(UUID.randomUUID());
        String answer = createAnswer(author, question);

        call(author, put("/api/answers/" + answer + "/vote")).andExpect(status().isBadRequest());
        call(voter, put("/api/answers/" + answer + "/vote")).andExpect(status().isNoContent());
        call(voter, put("/api/answers/" + answer + "/vote")).andExpect(status().isNoContent());

        call(voter, get("/api/questions/" + question))
                .andExpect(jsonPath("$.answers[0].voteCount").value(1))
                .andExpect(jsonPath("$.answers[0].votedByMe").value(true));
    }

    @Test
    void questionsCanBeSearched() throws Exception {
        UUID user = UUID.randomUUID();
        createQuestion(user);
        call(user, get("/api/questions").param("q", "BINARY").param("subjectId", SUBJECT).param("sort", "POPULAR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("How does binary search work?"));
        call(user, get("/api/questions").param("q", "%%%"))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void classCapacityMeetingLinkAndCompletionRules() throws Exception {
        UUID teacher = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        String id = createClass(teacher, 1);

        call(second, get("/api/classes/" + id)).andExpect(jsonPath("$.meetingLink").isEmpty());
        call(first, put("/api/classes/" + id + "/enrollment"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingLink").value("https://meet.example.com/abc"));
        call(second, put("/api/classes/" + id + "/enrollment")).andExpect(status().isConflict());
        call(first, get("/api/classes").param("view", "ENROLLED"))
                .andExpect(jsonPath("$.totalItems").value(1));

        call(teacher, post("/api/classes/" + id + "/complete")).andExpect(status().isConflict());
        clock.advance(Duration.ofDays(2));
        call(teacher, post("/api/classes/" + id + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.session.status").value("COMPLETED"));
    }

    @Test
    void onlyStaffCanAddSubjectsAndTokensAreRequired() throws Exception {
        mvc.perform(get("/api/questions")).andExpect(status().isUnauthorized());
        String body = "{\"name\":\"Compiler Design\"}";
        call(UUID.randomUUID(), post("/api/subjects").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/subjects").contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated());
    }

    private String createQuestion(UUID user) throws Exception {
        return id(call(user, post("/api/questions").contentType(MediaType.APPLICATION_JSON).content("""
                {"subjectId":"%s","title":"How does binary search work?","body":"Please explain."}
                """.formatted(SUBJECT))), "$.question.id");
    }

    private String createAnswer(UUID user, String question) throws Exception {
        return id(call(user, post("/api/questions/" + question + "/answers")
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Halve the range each step.\"}")), "$.id");
    }

    private String createClass(UUID teacher, int capacity) throws Exception {
        return id(call(teacher, post("/api/classes").contentType(MediaType.APPLICATION_JSON).content("""
                {"subjectId":"%s","title":"Trees","description":"Basics","capacity":%d,"startsAt":"%s",
                 "durationMinutes":60,"meetingLink":"https://meet.example.com/abc"}
                """.formatted(SUBJECT, capacity, clock.instant().plus(Duration.ofDays(1))))), "$.session.id");
    }

    private String id(ResultActions result, String path) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, path);
    }

    private ResultActions call(UUID user, MockHttpServletRequestBuilder request) throws Exception {
        List<String> roles = List.of("STUDENT");
        return mvc.perform(request.with(jwt()
                .jwt(j -> j.subject(user.toString()).claim("roles", roles))
                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))));
    }
}
