package com.peersphere.community;

import com.jayway.jsonpath.JsonPath;
import com.peersphere.community.client.IdentityClient;
import com.peersphere.community.client.IdentityClient.MentorProfile;
import com.peersphere.community.event.OutboxRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CommunityFlowTest.TestClockConfig.class)
class CommunityFlowTest {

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
    @MockitoBean
    private IdentityClient identity;

    @Test
    void membershipAndModerationRules() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        String community = createCommunity(owner, "Robotics " + UUID.randomUUID());

        call(member, put("/api/communities/" + community + "/membership")).andExpect(status().isOk());
        call(member, put("/api/communities/" + community + "/membership")).andExpect(status().isOk());
        call(other, put("/api/communities/" + community + "/membership")).andExpect(status().isOk());
        call(owner, get("/api/communities/" + community)).andExpect(jsonPath("$.community.memberCount").value(3));

        call(owner, delete("/api/communities/" + community + "/membership")).andExpect(status().isConflict());
        call(member, put("/api/communities/" + community + "/members/" + other + "/role")
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MODERATOR\"}"))
                .andExpect(status().isForbidden());
        call(owner, put("/api/communities/" + community + "/members/" + other + "/role")
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MODERATOR\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("MODERATOR"));

        call(other, delete("/api/communities/" + community + "/members/" + owner)).andExpect(status().isForbidden());
        call(other, delete("/api/communities/" + community + "/members/" + member)).andExpect(status().isNoContent());
        call(owner, get("/api/communities/" + community)).andExpect(jsonPath("$.community.memberCount").value(2));
    }

    @Test
    void duplicateCommunityNamesAreRejected() throws Exception {
        UUID owner = UUID.randomUUID();
        String name = "Chess " + UUID.randomUUID();
        createCommunity(owner, name);
        call(owner, post("/api/communities").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name.toUpperCase() + "\",\"description\":\"x\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void discussionsAreMembersOnlyAndAnnouncementsAreStaffOnly() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        UUID outsider = UUID.randomUUID();
        String community = createCommunity(owner, "Open Source " + UUID.randomUUID());
        call(member, put("/api/communities/" + community + "/membership")).andExpect(status().isOk());

        String post = id(call(member, post("/api/communities/" + community + "/posts")
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Hello\",\"body\":\"First post\"}")),
                "$.post.id");
        call(outsider, get("/api/posts/" + post)).andExpect(status().isForbidden());
        call(outsider, get("/api/communities/" + community + "/posts")).andExpect(status().isForbidden());

        call(member, post("/api/communities/" + community + "/posts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"ANNOUNCEMENT\",\"title\":\"Rules\",\"body\":\"x\"}"))
                .andExpect(status().isForbidden());
        call(owner, post("/api/communities/" + community + "/posts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"ANNOUNCEMENT\",\"title\":\"Rules\",\"body\":\"x\"}"))
                .andExpect(status().isCreated());

        String comment = id(call(owner, post("/api/posts/" + post + "/comments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Welcome\"}")), "$.id");
        call(member, get("/api/posts/" + post))
                .andExpect(jsonPath("$.post.commentCount").value(1))
                .andExpect(jsonPath("$.comments[0].body").value("Welcome"));

        call(member, delete("/api/comments/" + comment)).andExpect(status().isForbidden());
        call(owner, delete("/api/comments/" + comment)).andExpect(status().isNoContent());
        call(member, get("/api/posts/" + post)).andExpect(jsonPath("$.post.commentCount").value(0));
        call(member, delete("/api/posts/" + post)).andExpect(status().isNoContent());
        call(owner, get("/api/posts/" + post)).andExpect(status().isNotFound());
    }

    @Test
    void eventCompletionRules() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        String community = createCommunity(owner, "Workshops " + UUID.randomUUID());
        call(member, put("/api/communities/" + community + "/membership")).andExpect(status().isOk());

        call(member, post("/api/communities/" + community + "/events").contentType(MediaType.APPLICATION_JSON)
                .content(eventJson())).andExpect(status().isForbidden());
        String event = id(call(owner, post("/api/communities/" + community + "/events")
                .contentType(MediaType.APPLICATION_JSON).content(eventJson())), "$.event.id");

        call(owner, put("/api/events/" + event + "/rsvp")).andExpect(status().isBadRequest());
        call(member, put("/api/events/" + event + "/rsvp")).andExpect(status().isOk());
        call(member, put("/api/events/" + event + "/rsvp"))
                .andExpect(jsonPath("$.event.rsvpCount").value(1))
                .andExpect(jsonPath("$.attending").value(true));

        call(owner, post("/api/events/" + event + "/complete")).andExpect(status().isConflict());
        clock.advance(Duration.ofDays(2));
        call(member, post("/api/events/" + event + "/complete")).andExpect(status().isForbidden());
        call(owner, post("/api/events/" + event + "/complete")).andExpect(status().isOk());
        call(owner, post("/api/events/" + event + "/complete")).andExpect(status().isOk());
        assertEquals(1, outbox.findAll().stream().filter(e -> e.getAggregateId().toString().equals(event)).count());
    }

    @Test
    void mentorshipLifecycleAwardsTheMentorOnlyOnMenteeConfirmation() throws Exception {
        UUID mentor = UUID.randomUUID();
        UUID mentee = UUID.randomUUID();
        when(identity.findProfile(eq(mentor), any())).thenReturn(Optional.of(new MentorProfile(mentor, true)));

        String id = id(call(mentee, post("/api/mentorship/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mentorId\":\"" + mentor + "\",\"message\":\"Help with GATE?\"}")), "$.id");
        call(mentee, post("/api/mentorship/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mentorId\":\"" + mentor + "\",\"message\":\"Again\"}")).andExpect(status().isConflict());

        call(mentee, post("/api/mentorship/requests/" + id + "/accept")).andExpect(status().isForbidden());
        call(mentee, post("/api/mentorship/requests/" + id + "/complete")).andExpect(status().isConflict());
        call(mentor, post("/api/mentorship/requests/" + id + "/accept"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
        call(mentor, get("/api/mentorship/requests").param("view", "INCOMING"))
                .andExpect(jsonPath("$.totalItems").value(1));

        call(mentor, post("/api/mentorship/requests/" + id + "/complete")).andExpect(status().isForbidden());
        call(mentee, post("/api/mentorship/requests/" + id + "/complete"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        call(mentee, post("/api/mentorship/requests/" + id + "/complete")).andExpect(status().isOk());
        assertEquals(1, outbox.findAll().stream().filter(e -> e.getAggregateId().toString().equals(id)).count());
    }

    @Test
    void mentorshipRequestValidation() throws Exception {
        UUID mentee = UUID.randomUUID();
        UUID unwilling = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        when(identity.findProfile(eq(unwilling), any())).thenReturn(Optional.of(new MentorProfile(unwilling, false)));
        when(identity.findProfile(eq(missing), any())).thenReturn(Optional.empty());

        call(mentee, post("/api/mentorship/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mentorId\":\"" + mentee + "\",\"message\":\"me\"}")).andExpect(status().isBadRequest());
        call(mentee, post("/api/mentorship/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mentorId\":\"" + unwilling + "\",\"message\":\"hi\"}")).andExpect(status().isConflict());
        call(mentee, post("/api/mentorship/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mentorId\":\"" + missing + "\",\"message\":\"hi\"}")).andExpect(status().isNotFound());
    }

    @Test
    void tokensAreRequired() throws Exception {
        mvc.perform(get("/api/communities")).andExpect(status().isUnauthorized());
    }

    private String eventJson() {
        return """
                {"title":"Intro session","description":"Basics","startsAt":"%s","durationMinutes":60}
                """.formatted(clock.instant().plus(Duration.ofDays(1)));
    }

    private String createCommunity(UUID owner, String name) throws Exception {
        return id(call(owner, post("/api/communities").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"description\":\"A community\",\"category\":\"Tech\"}")),
                "$.community.id");
    }

    private String id(ResultActions result, String path) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, path);
    }

    private ResultActions call(UUID user, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(jwt()
                .jwt(j -> j.subject(user.toString()).tokenValue("test-token"))
                .authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))));
    }
}
