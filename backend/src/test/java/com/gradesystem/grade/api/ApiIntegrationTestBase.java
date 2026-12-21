package com.gradesystem.grade.api;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiIntegrationTestBase {
    protected static final String ADMIN = "admin";
    protected static final String TEACHER1 = "teacher1";
    protected static final String TEACHER2 = "teacher2";
    protected static final String STUDENT1 = "student1";
    protected static final String ADMIN_PASSWORD = "Admin@123";
    protected static final String TEACHER_PASSWORD = "Teacher@123";
    protected static final String STUDENT_PASSWORD = "Student@123";

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;

    protected String token(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new LoginPayload(username, password))))
                .andExpect(status().isOk())
                .andReturn();
        return node(result).path("data").path("token").asText();
    }

    protected String adminToken() throws Exception { return token(ADMIN, ADMIN_PASSWORD); }
    protected String teacher1Token() throws Exception { return token(TEACHER1, TEACHER_PASSWORD); }
    protected String teacher2Token() throws Exception { return token(TEACHER2, TEACHER_PASSWORD); }
    protected String student1Token() throws Exception { return token(STUDENT1, STUDENT_PASSWORD); }

    protected String bearer(String token) { return "Bearer " + token; }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected JsonNode node(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @AfterEach
    void cleanTestUploads() throws Exception {
        Path dir = Path.of("target", "test-uploads");
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (Exception ignored) { }
            });
        }
    }

    private record LoginPayload(String username, String password) { }
}