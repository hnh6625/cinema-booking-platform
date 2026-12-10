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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
public class AuthLogoutIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"refreshToken":"%s"}
                    """.formatted(refreshToken)));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"refreshToken":"%s"}
                    """.formatted(refreshToken)));
    }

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

    @Test
    void logout_withValidToken_returns204AndTheTokenCanNoLongerBeRefreshed() throws Exception {
        saveUser();
        String token = loginAndGetRefreshToken();

        logout(token).andExpect(status().isNoContent());

        refresh(token).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_twiceWithTheSameToken_bothReturn204() throws Exception {
        saveUser();
        String token = loginAndGetRefreshToken();

        logout(token).andExpect(status().isNoContent());
        logout(token).andExpect(status().isNoContent());
    }

    @Test
    void logout_withUnknownToken_returns204() throws Exception {
        logout("this-token-does-not-exist").andExpect(status().isNoContent());
    }

    @Test
    void logout_withBlankToken_returns400() throws Exception {
        logout("   ").andExpect(status().isBadRequest());
    }

    @Test
    void logout_revokesOnlyThePresentedToken_otherSessionsStayLoggedIn() throws Exception {
        saveUser();
        String phone = loginAndGetRefreshToken();
        String laptop = loginAndGetRefreshToken();

        logout(phone).andExpect(status().isNoContent());

        refresh(laptop).andExpect(status().isOk());
    }
}
