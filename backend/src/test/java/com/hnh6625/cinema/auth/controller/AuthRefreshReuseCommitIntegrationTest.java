package com.hnh6625.cinema.auth.controller;


import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AuthRefreshReuseCommitIntegrationTest extends AbstractIntegrationTest {
    private static final String EMAIL = "reuse@x.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from refresh_tokens where user_id in (select id from users where email = ?)", EMAIL);
        jdbcTemplate.update("delete from users where email = ?", EMAIL);
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken":"%s"}
                        """.formatted(refreshToken)));
    }

    @Test
    void reusingAUsedToken_revokesTheOtherTokensForRealAndCommitsIt() throws Exception {
        userRepository.save(new User(EMAIL, "+84907777777",
                passwordEncoder.encode("password123"), Role.USER, Instant.now()));
        String loginBody = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"reuse@x.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String first = JsonPath.read(loginBody, "$.refreshToken");
        String refreshBody = refresh(first).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String second = JsonPath.read(refreshBody, "$.refreshToken");

        refresh(first).andExpect(status().isUnauthorized());

        Integer stillActive = jdbcTemplate.queryForObject("""
                select count(*) from refresh_tokens rt join users u on u.id = rt.user_id
                where u.email = ? and rt.revoked_at is null
                """, Integer.class, EMAIL);
        assertThat(stillActive).isZero();
        refresh(second).andExpect(status().isUnauthorized());
    }
}