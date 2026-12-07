package com.example.payment.service;

import com.example.payment.dto.CreateUserRequest;
import com.example.payment.dto.UpdateUserRequest;
import com.example.payment.dto.UserResponse;
import com.example.payment.exception.DuplicateUserException;
import com.example.payment.exception.ResourceInUseException;
import com.example.payment.exception.ResourceNotFoundException;
import com.example.payment.model.User;
import com.example.payment.repository.PaymentRepository;
import com.example.payment.repository.UserRepository;
import com.example.payment.util.PhoneUtils;
import com.example.payment.util.SequenceGeneratorService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private static final String USER_SEQUENCE = "users";

    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final SequenceGeneratorService sequenceGeneratorService;
    private final PaymentNotificationService paymentNotificationService;

    public UserService(UserRepository userRepository, PaymentRepository paymentRepository,
                        SequenceGeneratorService sequenceGeneratorService,
                        PaymentNotificationService paymentNotificationService) {
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
        this.sequenceGeneratorService = sequenceGeneratorService;
        this.paymentNotificationService = paymentNotificationService;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + id + " was not found"));
        return toResponse(user);
    }

    public UserResponse searchByPhone(String phoneNumber) {
        User user = findUserByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No user found with phone number " + phoneNumber));
        return toResponse(user);
    }

    public UserResponse searchByIdentifier(String identifier) {
        Optional<User> user = identifier != null && identifier.contains("@")
                ? userRepository.findByEmailIgnoreCase(identifier.trim())
                : findUserByPhoneNumber(identifier);
        return user.map(this::toResponse).orElseThrow(() -> new ResourceNotFoundException(
                "No user found with email or phone number " + identifier));
    }

    Optional<User> findUserByPhoneNumber(String phoneNumber) {
        return PhoneUtils.lookupVariants(phoneNumber).stream()
                .map(userRepository::findByPhoneNumber)
                .flatMap(Optional::stream)
                .findFirst();
    }

    /**
     * Full registration flow. A unique email address or phone number is required.
     */
    public UserResponse createUser(CreateUserRequest request) {
        String contact = request.getContact().trim();
        boolean isEmail = contact.contains("@");
        String email = isEmail ? contact.toLowerCase(java.util.Locale.ROOT) : null;
        String normalizedPhone = isEmail ? null : normalizePhone(contact);
        if (isEmail && !contact.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email address or phone number.");
        }
        if (!isEmail && !contact.matches("^\\+?[0-9]{7,15}$")) {
            throw new IllegalArgumentException("Enter a valid email address or phone number.");
        }
        if (normalizedPhone != null) {
            findUserByPhoneNumber(normalizedPhone).ifPresent(existing -> {
                throw new DuplicateUserException("User with phone number " + contact + " already exists");
            });
        }
        if (email != null) {
            userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
                throw new DuplicateUserException("User with email " + email + " already exists");
            });
        }

        User user = User.builder()
                .id(sequenceGeneratorService.nextValue(USER_SEQUENCE))
                .fullName(request.getFullName())
                .email(email)
                .phoneNumber(normalizedPhone)
                .address(request.getAddress())
                .memberType(request.getMemberType())
                .createdBy(request.getCreatedBy())
                .created(LocalDateTime.now())
                .build();

        UserResponse created = toResponse(userRepository.save(user));
        paymentNotificationService.notifyUserJoined(created);
        return created;
    }

    /**
     * Updates an existing user's registration details. Rejects a phone number or email
     * that would collide with a *different* user, same as registration does.
     */
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + id + " was not found"));

        String normalizedPhone = request.getPhoneNumber() == null || request.getPhoneNumber().isBlank()
                ? null : normalizePhone(request.getPhoneNumber());
        if (normalizedPhone != null) {
            if (!normalizedPhone.matches("^\\+?[0-9]{7,15}$")) {
                throw new IllegalArgumentException("Enter a valid phone number.");
            }
            findUserByPhoneNumber(normalizedPhone)
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        throw new DuplicateUserException("User with phone number " + normalizedPhone + " already exists");
                    });
        }
        String email = request.getEmail() == null || request.getEmail().isBlank()
                ? null : request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (email != null) {
            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalArgumentException("Enter a valid email address.");
            }
            userRepository.findByEmailIgnoreCase(email)
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        throw new DuplicateUserException("User with email " + email + " already exists");
                    });
        }
        if (email == null && normalizedPhone == null) {
            throw new IllegalArgumentException("Provide an email address or phone number.");
        }

        user.setFullName(request.getFullName());
        user.setEmail(email);
        user.setPhoneNumber(normalizedPhone);
        user.setAddress(request.getAddress());
        user.setMemberType(request.getMemberType());
        user.setCreatedBy(request.getCreatedBy());

        return toResponse(userRepository.save(user));
    }

    /**
     * Deletes a user. Blocked when the user still has payment records, since those
     * reference the user by id and would otherwise be orphaned.
     */
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + id + " was not found"));

        if (!paymentRepository.findByUserId(id).isEmpty()) {
            throw new ResourceInUseException(
                    "User with id " + id + " has existing payment records and cannot be deleted");
        }

        userRepository.delete(user);
    }

    /**
     * Finds an existing user by phone, or creates a lightweight record on the fly.
     * Used by PaymentService when recording a payment for a brand-new user who hasn't
     * gone through full registration yet. {@code createdBy} is carried over from the
     * payment request that triggered this lightweight creation.
     */
    User findOrCreateUser(String phoneNumber, String fullName, String createdBy) {
        String normalizedPhone = normalizePhone(phoneNumber);
        return findUserByPhoneNumber(normalizedPhone)
                .orElseGet(() -> {
                    if (fullName == null || fullName.isBlank()) {
                        throw new IllegalArgumentException(
                                "No user exists with phone number " + phoneNumber
                                        + ". Provide 'fullName' to create a new user.");
                    }
                    User user = User.builder()
                            .id(sequenceGeneratorService.nextValue(USER_SEQUENCE))
                            .fullName(fullName)
                            .phoneNumber(normalizedPhone)
                            .createdBy(createdBy)
                            .created(LocalDateTime.now())
                            .build();
                    return userRepository.save(user);
                });
    }

    private String normalizePhone(String phone) {
        return PhoneUtils.normalize(phone);
    }

    private UserResponse toResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .address(user.getAddress())
                .memberType(user.getMemberType())
                .createdBy(user.getCreatedBy())
                .created(user.getCreated())
                .build();
    }
}
