package com.manemade.controller;

import com.manemade.model.User;
import com.manemade.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Test
    void userListDoesNotExposeOtpCredentials() throws Exception {
        User user = new User("seller@example.com");
        user.setId(8L);
        user.setRole("SELLER");
        user.setOtp("123456");

        when(authService.getAllUsers()).thenReturn(List.of(user));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("seller@example.com"))
                .andExpect(jsonPath("$[0].otp").doesNotExist())
                .andExpect(jsonPath("$[0].otpExpiry").doesNotExist())
                .andExpect(jsonPath("$[0].role").doesNotExist());
    }
}
