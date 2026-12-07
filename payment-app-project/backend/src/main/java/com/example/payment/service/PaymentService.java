package com.example.payment.service;

import com.example.payment.dto.CreatePaymentRequest;
import com.example.payment.dto.PaymentResponse;
import com.example.payment.dto.UpdatePaymentRequest;
import com.example.payment.dto.UserPaymentSummary;
import com.example.payment.dto.UserResponse;
import com.example.payment.exception.ResourceNotFoundException;
import com.example.payment.model.Payment;
import com.example.payment.model.PaymentConfirmationStatus;
import com.example.payment.model.PaymentPurpose;
import com.example.payment.model.User;
import com.example.payment.repository.PaymentRepository;
import com.example.payment.repository.UserRepository;
import com.example.payment.util.SequenceGeneratorService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PaymentService {

    private static final String PAYMENT_SEQUENCE = "payments";
    private static final String PAYMENT_ID_PREFIX = "PAY-";
    private static final int PAYMENT_ID_PAD_LENGTH = 6;

    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final SequenceGeneratorService sequenceGeneratorService;
    private final ReceiptVerificationService receiptVerificationService;
    private final PaymentNotificationService paymentNotificationService;

    public PaymentService(PaymentRepository paymentRepository, UserRepository userRepository,
                           UserService userService, SequenceGeneratorService sequenceGeneratorService,
                           ReceiptVerificationService receiptVerificationService,
                           PaymentNotificationService paymentNotificationService) {
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.sequenceGeneratorService = sequenceGeneratorService;
        this.receiptVerificationService = receiptVerificationService;
        this.paymentNotificationService = paymentNotificationService;
    }

    public List<PaymentResponse> getAllPayments() {
        List<Payment> payments = paymentRepository.findAll();
        Map<Long, User> usersById = indexUsers();
        return payments.stream()
                .map(p -> toResponse(p, usersById.get(p.getUserId())))
                .toList();
    }

    public PaymentResponse getPaymentById(String id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment with id " + id + " was not found"));
        User user = null;
        if (payment.getUserId() != null) {
            user = userRepository.findById(payment.getUserId()).orElse(null);
        }
        return toResponse(payment, user);
    }

    public List<PaymentResponse> getPaymentsByUserId(Long userId) {
        // Ensure the user exists so callers get a clean 404 rather than an empty list for typos.
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + userId + " was not found"));
        return paymentRepository.findByUserId(userId).stream()
                .map(p -> toResponse(p, user))
                .toList();
    }

    /**
     * Free-text search across payment id, user name, and phone number.
     */
    public List<PaymentResponse> search(String query) {
        if (query == null || query.isBlank()) {
            return getAllPayments();
        }
        String normalized = query.trim().toLowerCase();
        Map<Long, User> usersById = indexUsers();

        return paymentRepository.findAll().stream()
                .filter(p -> {
                    User user = usersById.get(p.getUserId());
                    boolean matchesId = p.getId() != null && p.getId().toLowerCase().contains(normalized);
                    boolean matchesName = user != null && user.getFullName() != null
                            && user.getFullName().toLowerCase().contains(normalized);
                    boolean matchesPhone = user != null && user.getPhoneNumber() != null
                            && user.getPhoneNumber().toLowerCase().contains(normalized);
                    return matchesId || matchesName || matchesPhone;
                })
                .map(p -> toResponse(p, usersById.get(p.getUserId())))
                .toList();
    }

    public PaymentResponse createPayment(CreatePaymentRequest request, MultipartFile receipt) {
        String receiptFileName = receipt == null || receipt.isEmpty() ? null
                : receiptVerificationService.verifyAndStore(receipt, request.getAmount(), request.getCurrency());
        User user = null;
        String phone = request.getPhoneNumber() == null || request.getPhoneNumber().isBlank()
                ? null : request.getPhoneNumber().trim();
        String email = request.getEmail() == null || request.getEmail().isBlank()
                ? null : request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);

        if (email != null) {
            user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        } else if (phone != null) {
            user = userService.findUserByPhoneNumber(phone).orElse(null);
        }

        if (user == null && phone != null) {
            if (request.getFullName() != null && !request.getFullName().isBlank()) {
                // Create a lightweight user when fullName provided
                user = userService.findOrCreateUser(phone, request.getFullName(), request.getCreatedBy());
            }
        }
        if (user == null && Boolean.FALSE.equals(request.getIsVisitor())) {
            throw new IllegalArgumentException("No registered user found for that email or phone number. Please register first.");
        }
        if (user == null && phone == null && email == null) {
            throw new IllegalArgumentException("Enter an email address or phone number.");
        }

        Payment.PaymentBuilder builder = Payment.builder()
                .id(generateNextPaymentId())
                .visitor(Boolean.TRUE.equals(request.getIsVisitor()))
                .payerEmail(user != null && user.getEmail() != null ? user.getEmail() : email)
                .payerName(user != null ? user.getFullName() : request.getFullName())
                .paymentType(request.getPaymentType())
                .paymentPurpose(request.getPaymentPurpose())
                .paymentFrequency(request.getPaymentFrequency())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .receiptFileName(receiptFileName)
                .createdBy(request.getCreatedBy())
                .created(LocalDateTime.now())
                .confirmationStatus(PaymentConfirmationStatus.PENDING)
                .confirmationToken(UUID.randomUUID().toString());

        if (user != null) builder.userId(user.getId());

        Payment payment = builder.build();

        Payment saved = paymentRepository.save(payment);
        String payerName = user != null ? user.getFullName()
                : (saved.getPayerName() != null && !saved.getPayerName().isBlank()
                ? saved.getPayerName() : saved.getCreatedBy());
        paymentNotificationService.notifyAdmin(saved.getId(), saved.getConfirmationToken(), payerName,
                saved.getAmount(), saved.getCurrency().name(), saved.getCreated());
        return toResponse(saved, user);
    }

    public PaymentResponse confirmByToken(String token) {
        Payment payment = findByConfirmationToken(token);
        if (payment.getConfirmationStatus() == PaymentConfirmationStatus.PENDING) {
            payment.setConfirmationStatus(PaymentConfirmationStatus.CONFIRMED);
            payment = paymentRepository.save(payment);
            User confirmedUser = payment.getUserId() != null
                    ? userRepository.findById(payment.getUserId()).orElse(null) : null;
            String recipient = confirmedUser != null && confirmedUser.getEmail() != null
                    ? confirmedUser.getEmail() : payment.getPayerEmail();
            String payerName = confirmedUser != null ? confirmedUser.getFullName()
                    : (payment.getPayerName() != null && !payment.getPayerName().isBlank()
                    ? payment.getPayerName() : payment.getCreatedBy());
            paymentNotificationService.notifyPayerVerified(payment.getId(), recipient, payerName,
                    payment.getAmount(), payment.getCurrency().name());
        }
        User user = payment.getUserId() != null ? userRepository.findById(payment.getUserId()).orElse(null) : null;
        return toResponse(payment, user);
    }

    public PaymentResponse rejectByToken(String token) {
        Payment payment = findByConfirmationToken(token);
        if (payment.getConfirmationStatus() == PaymentConfirmationStatus.PENDING) {
            payment.setConfirmationStatus(PaymentConfirmationStatus.NOT_CONFIRMED);
            paymentRepository.save(payment);
        }
        User user = payment.getUserId() != null ? userRepository.findById(payment.getUserId()).orElse(null) : null;
        return toResponse(payment, user);
    }

    private Payment findByConfirmationToken(String token) {
        return paymentRepository.findByConfirmationToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("No payment found for this confirmation link"));
    }

    public PaymentResponse updatePayment(String id, UpdatePaymentRequest request) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment with id " + id + " was not found"));

        payment.setVisitor(Boolean.TRUE.equals(request.getIsVisitor()));
        payment.setPaymentType(request.getPaymentType());
        payment.setPaymentPurpose(request.getPaymentPurpose());
        payment.setPaymentFrequency(request.getPaymentFrequency());
        payment.setAmount(request.getAmount());
        payment.setCurrency(request.getCurrency());
        payment.setCreatedBy(request.getCreatedBy());

        Payment saved = paymentRepository.save(payment);
        User user = userRepository.findById(saved.getUserId()).orElse(null);
        return toResponse(saved, user);
    }

    public void deletePayment(String id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment with id " + id + " was not found"));
        paymentRepository.delete(payment);
    }

    public UserPaymentSummary getUserSummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + userId + " was not found"));

        List<Payment> payments = paymentRepository.findByUserId(userId);

        BigDecimal totalLoans = sumByPurpose(payments, PaymentPurpose.LOAN);
        BigDecimal totalDonations = sumByPurpose(payments, PaymentPurpose.DONATION);
        BigDecimal totalAmount = totalLoans.add(totalDonations);

        UserResponse userResponse = UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .address(user.getAddress())
                .memberType(user.getMemberType())
                .createdBy(user.getCreatedBy())
                .created(user.getCreated())
                .build();

        List<PaymentResponse> paymentResponses = payments.stream()
                .map(p -> toResponse(p, user))
                .toList();

        return UserPaymentSummary.builder()
                .user(userResponse)
                .totalPayments(payments.size())
                .totalLoans(totalLoans)
                .totalDonations(totalDonations)
                .totalAmount(totalAmount)
                .payments(paymentResponses)
                .build();
    }

    private String generateNextPaymentId() {
        long next = sequenceGeneratorService.nextValue(PAYMENT_SEQUENCE);
        return PAYMENT_ID_PREFIX + String.format("%0" + PAYMENT_ID_PAD_LENGTH + "d", next);
    }

    // NOTE: this summary intentionally does not attempt to convert across currencies -
    // totals are simple sums. For multi-currency users, consider breaking totals down
    // per-currency in a future iteration.
    private BigDecimal sumByPurpose(List<Payment> payments, PaymentPurpose purpose) {
        return payments.stream()
                .filter(p -> p.getPaymentPurpose() == purpose)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<Long, User> indexUsers() {
        return userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    private PaymentResponse toResponse(Payment payment, User user) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .userId(payment.getUserId())
                .userName(user != null ? user.getFullName() : payment.getPayerName())
                .phoneNumber(user != null ? user.getPhoneNumber() : null)
                .email(user != null ? user.getEmail() : payment.getPayerEmail())
                .isVisitor(payment.isVisitor())
                .paymentType(payment.getPaymentType())
                .paymentPurpose(payment.getPaymentPurpose())
                .paymentFrequency(payment.getPaymentFrequency())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .receiptFileName(payment.getReceiptFileName())
                .createdBy(payment.getCreatedBy())
                .created(payment.getCreated())
                .confirmationStatus(payment.getConfirmationStatus())
                .build();
    }
}
