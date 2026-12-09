package com.hnh6625.cinema.auth.controller;

import com.hnh6625.cinema.AbstractIntegrationTest;
import com.hnh6625.cinema.auth.entity.Role;
import com.hnh6625.cinema.auth.entity.User;
import com.hnh6625.cinema.auth.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
public class AuthRefreshIntegrationTest extends AbstractIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    private void saveUser() {
        userRepository.save(new User("a@x.com", "+84901234567",
                passwordEncoder.encode("password123"), Role.USER, Instant.now()));
    }

    private String loginAndGetRefreshToken() throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"a@x.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.refreshToken");
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken":"%s"}
                        """.formatted(refreshToken)));
    }

    @Test
    void refresh_withValidToken_returns200WithNewTokens() throws Exception {
        saveUser();
        String oldToken = loginAndGetRefreshToken();

        String body = refresh(oldToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();

        String newToken = JsonPath.read(body, "$.refreshToken");
        assertThat(newToken).isNotEqualTo(oldToken);
    }

    @Test
    void refresh_usingTheSameTokenTwice_secondAttemptReturns401() throws Exception {
        saveUser();
        String token = loginAndGetRefreshToken();

        refresh(token).andExpect(status().isOk());

        refresh(token).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_afterReuse_theNewlyIssuedTokenStopsWorkingToo() throws Exception {
        saveUser();
        String first = loginAndGetRefreshToken();
        String body = refresh(first).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String second = JsonPath.read(body, "$.refreshToken");

        refresh(first).andExpect(status().isUnauthorized());

        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_withUnknownToken_returns401() throws Exception {
        refresh("this-token-does-not-exist").andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_withExpiredToken_returns401() throws Exception {
        saveUser();
        String token = loginAndGetRefreshToken();
        jdbcTemplate.update("update refresh_tokens set expires_at = now() - interval '1 second'");

        refresh(token).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_withBlankToken_returns400() throws Exception {
        refresh("   ").andExpect(status().isBadRequest());
    }
}