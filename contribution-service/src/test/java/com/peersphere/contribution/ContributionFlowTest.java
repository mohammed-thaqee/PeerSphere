package com.peersphere.contribution;

import com.jayway.jsonpath.JsonPath;
import com.peersphere.contribution.messaging.EventProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ContributionFlowTest.TestClockConfig.class)
class ContributionFlowTest {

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
    private EventProcessor processor;

    @Test
    void acceptedAnswerAwardsPointsOnceEvenIfDeliveredAgain() throws Exception {
        UUID user = UUID.randomUUID();
        UUID answer = UUID.randomUUID();
        String message = event("AnswerAccepted", user, answer, "2030-01-01T10:00:00Z");

        processor.handle(message);
        processor.handle(message);
        processor.handle(event("AnswerAccepted", user, answer, "2030-01-01T10:00:00Z"));

        call(user, "STUDENT", get("/api/contributions/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPoints").value(10))
                .andExpect(jsonPath("$.acceptedAnswers").value(1))
                .andExpect(jsonPath("$.rank").isNumber())
                .andExpect(jsonPath("$.achievements[0].code").value("FIRST_ACCEPTED_ANSWER"));
    }

    @Test
    void dailyLimitStopsPointFarming() throws Exception {
        UUID user = UUID.randomUUID();
        for (int i = 0; i < 12; i++) {
            processor.handle(event("AnswerAccepted", user, UUID.randomUUID(), "2030-02-01T10:00:00Z"));
        }
        // The default limit is 10 awards a day, 10 points each.
        call(user, "STUDENT", get("/api/contributions/me")).andExpect(jsonPath("$.totalPoints").value(100));
        call(user, "STUDENT", get("/api/contributions/me/history"))
                .andExpect(jsonPath("$.totalItems").value(12));

        processor.handle(event("AnswerAccepted", user, UUID.randomUUID(), "2030-02-02T09:00:00Z"));
        call(user, "STUDENT", get("/api/contributions/me")).andExpect(jsonPath("$.totalPoints").value(110));
    }

    @Test
    void badMessagesAreRejectedAndUnknownOnesIgnored() {
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> processor.handle("this is not json"));
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> processor.handle(
                "{\"eventId\":\"" + UUID.randomUUID() + "\",\"type\":\"ClassCompleted\"}"));
        assertDoesNotThrow(() -> processor.handle(event("SomethingElse", UUID.randomUUID(), UUID.randomUUID(),
                "2030-01-01T10:00:00Z")));
    }

    @Test
    void tiedUsersShareARank() throws Exception {
        UUID top = UUID.randomUUID();
        UUID tiedA = UUID.randomUUID();
        UUID tiedB = UUID.randomUUID();
        processor.handle(event("ClassCompleted", top, UUID.randomUUID(), "2030-03-01T10:00:00Z"));
        processor.handle(event("ClassCompleted", top, UUID.randomUUID(), "2030-03-01T11:00:00Z"));
        processor.handle(event("ClassCompleted", tiedA, UUID.randomUUID(), "2030-03-01T10:00:00Z"));
        processor.handle(event("ClassCompleted", tiedB, UUID.randomUUID(), "2030-03-01T10:00:00Z"));

        int topRank = rank(top);
        assertTrue(topRank < rank(tiedA));
        assertTrue(rank(tiedA) == rank(tiedB));
        call(top, "STUDENT", get("/api/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].rank").value(1));
    }

    @Test
    void volunteeringHoursNeedApprovalFromTheCoordinatorWhoCreatedIt() throws Exception {
        UUID coordinator = UUID.randomUUID();
        UUID otherCoordinator = UUID.randomUUID();
        UUID student = UUID.randomUUID();

        call(student, "STUDENT", post("/api/volunteering/opportunities")
                .contentType(MediaType.APPLICATION_JSON).content(opportunityJson())).andExpect(status().isForbidden());
        String opportunity = created(call(coordinator, "COORDINATOR", post("/api/volunteering/opportunities")
                .contentType(MediaType.APPLICATION_JSON).content(opportunityJson())), "$.opportunity.id");

        call(coordinator, "COORDINATOR", put("/api/volunteering/opportunities/" + opportunity + "/registration"))
                .andExpect(status().isBadRequest());
        String registration = JsonPath.read(call(student, "STUDENT",
                put("/api/volunteering/opportunities/" + opportunity + "/registration"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");

        call(student, "STUDENT", post("/api/volunteering/opportunities/" + opportunity + "/registration/submit")
                .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":90}")).andExpect(status().isConflict());

        clock.advance(Duration.ofDays(2));
        call(student, "STUDENT", post("/api/volunteering/opportunities/" + opportunity + "/registration/submit")
                .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":600}")).andExpect(status().isBadRequest());
        call(student, "STUDENT", post("/api/volunteering/opportunities/" + opportunity + "/registration/submit")
                .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":90,\"note\":\"Helped run the desk\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));

        call(student, "STUDENT", post("/api/volunteering/registrations/" + registration + "/approve"))
                .andExpect(status().isForbidden());
        call(otherCoordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/approve"))
                .andExpect(status().isForbidden());
        call(student, "STUDENT", get("/api/contributions/me")).andExpect(jsonPath("$.totalPoints").value(0));

        call(coordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/approve"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        call(coordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/approve"))
                .andExpect(status().isOk());

        // 90 minutes at 5 points an hour, rounded down.
        call(student, "STUDENT", get("/api/contributions/me"))
                .andExpect(jsonPath("$.totalPoints").value(7))
                .andExpect(jsonPath("$.verifiedVolunteeringMinutes").value(90));
        call(coordinator, "COORDINATOR", get("/api/volunteering/opportunities/" + opportunity + "/registrations"))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void rejectedHoursCanBeCorrectedAndResubmitted() throws Exception {
        UUID coordinator = UUID.randomUUID();
        UUID student = UUID.randomUUID();
        String opportunity = created(call(coordinator, "COORDINATOR", post("/api/volunteering/opportunities")
                .contentType(MediaType.APPLICATION_JSON).content(opportunityJson())), "$.opportunity.id");
        String registration = JsonPath.read(call(student, "STUDENT",
                put("/api/volunteering/opportunities/" + opportunity + "/registration"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        clock.advance(Duration.ofDays(2));

        call(student, "STUDENT", post("/api/volunteering/opportunities/" + opportunity + "/registration/submit")
                .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":120}")).andExpect(status().isOk());
        call(coordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/reject")
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"You left early\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        call(student, "STUDENT", post("/api/volunteering/opportunities/" + opportunity + "/registration/submit")
                .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":60}")).andExpect(status().isOk());
        call(coordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/approve")
                .contentType(MediaType.APPLICATION_JSON).content("{\"approvedMinutes\":90}"))
                .andExpect(status().isBadRequest());
        call(coordinator, "COORDINATOR", post("/api/volunteering/registrations/" + registration + "/approve")
                .contentType(MediaType.APPLICATION_JSON).content("{\"approvedMinutes\":45}"))
                .andExpect(status().isOk());
        call(student, "STUDENT", get("/api/contributions/me")).andExpect(jsonPath("$.totalPoints").value(3));
    }

    @Test
    void onlyAdminsChangePointRules() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        String body = "{\"points\":30,\"maxPerDay\":2}";

        call(user, "STUDENT", put("/api/admin/point-rules/CommunityEventCompleted")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        call(admin, "ADMIN", put("/api/admin/point-rules/Nonsense")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        call(admin, "ADMIN", put("/api/admin/point-rules/CommunityEventCompleted")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());

        processor.handle(event("CommunityEventCompleted", user, UUID.randomUUID(), "2030-04-01T10:00:00Z"));
        call(user, "STUDENT", get("/api/contributions/me")).andExpect(jsonPath("$.totalPoints").value(30));
    }

    @Test
    void tokensAreRequired() throws Exception {
        mvc.perform(get("/api/leaderboard")).andExpect(status().isUnauthorized());
    }

    private int rank(UUID user) throws Exception {
        String body = call(user, "STUDENT", get("/api/contributions/me")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.rank");
    }

    private String event(String type, UUID user, UUID source, String occurredAt) {
        return """
                {"eventId":"%s","type":"%s","occurredAt":"%s","userId":"%s","sourceId":"%s"}
                """.formatted(UUID.randomUUID(), type, occurredAt, user, source);
    }

    private String opportunityJson() {
        return """
                {"title":"Library desk","description":"Help at the desk","startsAt":"%s",
                 "durationMinutes":120,"capacity":5}
                """.formatted(clock.instant().plus(Duration.ofDays(1)));
    }

    private String created(ResultActions result, String path) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, path);
    }

    private ResultActions call(UUID user, String role, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(jwt()
                .jwt(j -> j.subject(user.toString()).claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
