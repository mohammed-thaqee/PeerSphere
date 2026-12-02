package com.peersphere.identity;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowTest {

    private static final String PASSWORD = "password123";

    @Autowired
    private MockMvc mvc;

    @Test
    void studentCanRegisterLogInAndReadOwnProfile() throws Exception {
        register("asha@college.edu", "STUDENT").andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String token = token("ASHA@college.edu", PASSWORD);

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha@college.edu"))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"));
    }

    @Test
    void profileCanBeUpdatedWithoutOptionalFields() throws Exception {
        register("ravi@college.edu", "STUDENT").andExpect(status().isCreated());

        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + token("ravi@college.edu", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Ravi K","department":"CSE","academicYear":3,"skills":["Java"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0]").value("Java"))
                .andExpect(jsonPath("$.willingToMentor").value(false));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        register("dup@college.edu", "STUDENT").andExpect(status().isCreated());
        register("Dup@college.edu", "STUDENT").andExpect(status().isConflict());
    }

    @Test
    void studentNeedsCollegeEmail() throws Exception {
        register("someone@gmail.com", "STUDENT").andExpect(status().isBadRequest());
    }

    @Test
    void weakPasswordAndAdminSelfRegistrationAreRejected() throws Exception {
        postJson("/api/auth/register", """
                {"email":"w@college.edu","password":"short","fullName":"W","accountType":"STUDENT"}
                """).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        register("evil@college.edu", "ADMIN").andExpect(status().isBadRequest());
    }

    @Test
    void accountLocksAfterRepeatedFailures() throws Exception {
        register("lock@college.edu", "STUDENT").andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            login("lock@college.edu", "wrong-password1").andExpect(status().isUnauthorized());
        }
        login("lock@college.edu", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void alumniMustBeApprovedByAdmin() throws Exception {
        String body = register("old@gmail.com", "ALUMNI").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        login("old@gmail.com", PASSWORD).andExpect(status().isForbidden());

        String adminToken = token("admin@college.edu", "admin-password-123");
        mvc.perform(put("/api/admin/users/" + id + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk());

        login("old@gmail.com", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void protectedRoutesRequireTheRightToken() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized());

        register("plain@college.edu", "STUDENT").andExpect(status().isCreated());
        mvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token("plain@college.edu", PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void mentorsCanBeFoundBySkill() throws Exception {
        register("mentor@college.edu", "STUDENT").andExpect(status().isCreated());
        register("seeker@college.edu", "STUDENT").andExpect(status().isCreated());
        mvc.perform(put("/api/users/me/profile")
                        .header("Authorization", "Bearer " + token("mentor@college.edu", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Mina Mentor","department":"CSE","willingToMentor":true,"skills":["Kubernetes"]}
                                """))
                .andExpect(status().isOk());

        String seeker = token("seeker@college.edu", PASSWORD);
        mvc.perform(get("/api/users/mentors").param("skill", "Kubernetes").param("department", "cse")
                        .header("Authorization", "Bearer " + seeker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Mina Mentor"))
                .andExpect(jsonPath("$[0].email").doesNotExist());
        mvc.perform(get("/api/users/mentors").param("skill", "Cobol")
                        .header("Authorization", "Bearer " + seeker))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void jwksExposesOnlyThePublicKey() throws Exception {
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].n").exists())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    private ResultActions register(String email, String type) throws Exception {
        return postJson("/api/auth/register", """
                {"email":"%s","password":"%s","fullName":"Test User","accountType":"%s"}
                """.formatted(email, PASSWORD, type));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", """
                {"email":"%s","password":"%s"}
                """.formatted(email, password));
    }

    private String token(String email, String password) throws Exception {
        String body = login(email, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
