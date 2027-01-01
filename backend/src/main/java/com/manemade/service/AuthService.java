package com.manemade.service;

import com.manemade.model.User;
import com.manemade.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.security.SecureRandom;

@Service
public class AuthService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    @Autowired
    private UserRepository userRepository;

    public String generateOtp(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        
        User user = userOpt.orElseGet(() -> {
            User newUser = new User(email);
            newUser.setCreatedAt(LocalDateTime.now());
            return newUser;
        });

        String otp = storeOtp(user);
        System.out.println("OTP for " + email + " is: " + otp);
        return otp;
    }

    public Optional<String> generateCustomerOtp(String email) {
        Optional<User> existingUser = userRepository.findByEmailIgnoreCase(email.trim());
        if (existingUser.isPresent() && "SELLER".equals(existingUser.get().getRole())) {
            return Optional.empty();
        }
        return Optional.of(generateOtp(email));
    }

    private String storeOtp(User user) {
        String otp = String.format("%06d", OTP_RANDOM.nextInt(1_000_000));
        user.setOtp(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
        userRepository.save(user);
        return otp;
    }

    public boolean verifyOtp(String email, String otp) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.getOtp() != null && user.getOtp().equals(otp) && user.getOtpExpiry().isAfter(LocalDateTime.now())) {
                user.setOtp(null);
                user.setOtpExpiry(null);
                userRepository.save(user);
                return true;
            }
        }
        return false;
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    public boolean isNewUser(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        return userOpt.isPresent() && (userOpt.get().getFirstName() == null || userOpt.get().getFirstName().isEmpty());
    }

    public User completeProfile(String email, String firstName, String lastName) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setFirstName(firstName);
            user.setLastName(lastName);
            return userRepository.save(user);
        }
        return null;
    }

    // New management methods
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }
}
