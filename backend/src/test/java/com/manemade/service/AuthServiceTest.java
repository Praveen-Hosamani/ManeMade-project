package com.manemade.service;

import com.manemade.model.User;
import com.manemade.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService();
        ReflectionTestUtils.setField(authService, "userRepository", userRepository);
    }

    @Test
    void generatesCustomerOtpForExistingSellerRoleWithoutChangingSellerLoginData() {
        User seller = new User("customer@example.com");
        seller.setRole("SELLER");
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(seller));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String otp = authService.generateCustomerOtp("customer@example.com");

        assertTrue(otp.matches("\\d{6}"));
        assertEquals("SELLER", seller.getRole());
        assertEquals(otp, seller.getOtp());
        assertNotNull(seller.getOtpExpiry());
        verify(userRepository).save(seller);
    }
}
