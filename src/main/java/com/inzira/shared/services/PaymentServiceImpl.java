package com.inzira.shared.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inzira.shared.dtos.PaymentRequest;
import com.inzira.shared.dtos.PaymentResponse;
import com.inzira.shared.dtos.PaymentStatus;
import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.Payment;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.BookingRepository;
import com.inzira.shared.repositories.PaymentRepository;
import com.inzira.shared.events.BookingEventsPublisher;
import com.inzira.shared.services.PDFTicketService; // used for ticket PDF generation

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    @Autowired private PaymentRepository paymentRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private StripePaymentService stripePaymentService;
    @Autowired private PDFTicketService pdfTicketService;
    @Autowired private BookingEventsPublisher eventsPublisher;
    @Autowired private EmailService emailService;

    @Override
    @Transactional
    public PaymentResponse initiatePayment(PaymentRequest request) {
        try {
            log.info("Initiating payment for booking: {}", request.getBookingId());
            Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
            if (paymentRepository.findByBookingId(request.getBookingId()).isPresent()) {
                return PaymentResponse.error("Payment already exists for this booking");
            }
            String txRef = generateTransactionReference();
            Payment payment = createPaymentRecord(request, booking, txRef);
            paymentRepository.save(payment);
            return processPaymentByMethod(request, payment);
        } catch (Exception e) {
            log.error("Error initiating payment: {}", e.getMessage(), e);
            return PaymentResponse.error("Failed to initiate payment: " + e.getMessage());
        }
    }

    @Override
    public PaymentStatus checkPaymentStatus(String reference) {
        try {
            Payment payment = paymentRepository.findByTransactionReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            PaymentStatus status = new PaymentStatus();
            status.setTransactionReference(payment.getTransactionReference());
            status.setStatus(payment.getStatus());
            status.setAmount(payment.getAmount());
            status.setCurrency(payment.getCurrency());
            status.setPaymentMethod(payment.getPaymentMethod());
            status.setCreatedAt(payment.getCreatedAt());
            status.setUpdatedAt(payment.getUpdatedAt());
            status.setFailureReason(payment.getFailureReason());
            status.setCompleted(!payment.getStatus().equals("PENDING"));
            status.setSuccessful("SUCCESS".equals(payment.getStatus()));
            return status;
        } catch (Exception e) {
            log.error("Error checking payment status: {}", e.getMessage(), e);
            PaymentStatus status = new PaymentStatus();
            status.setStatus("ERROR");
            status.setMessage("Failed to check payment status: " + e.getMessage());
            return status;
        }
    }

    @Override
    @Transactional
    public boolean processCallback(String reference, String callbackData) {
        try {
            Payment payment = paymentRepository.findByTransactionReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            payment.setCallbackData(callbackData);
            payment.setUpdatedAt(LocalDateTime.now());
            boolean success = processCallbackByMethod(payment, callbackData);
            if (success) {
                payment.setStatus("SUCCESS");
                payment.setUpdatedAt(LocalDateTime.now());
                Booking booking = payment.getBooking();
                booking.setPaymentStatus("PAID");
                booking.setStatus("CONFIRMED");
                ensureTicketPdf(booking);
                bookingRepository.save(booking);
                eventsPublisher.bookingConfirmed(booking.getId());
                // Send ticket email after successful confirmation
                sendTicketEmailIfPossible(booking);
            }
            paymentRepository.save(payment);
            return success;
        } catch (Exception e) {
            log.error("Error processing callback: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean cancelPayment(String reference) {
        try {
            Payment payment = paymentRepository.findByTransactionReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            if (!"PENDING".equals(payment.getStatus())) {
                log.warn("Cannot cancel payment with status: {}", payment.getStatus());
                return false;
            }
            payment.setStatus("CANCELLED");
            payment.setUpdatedAt(LocalDateTime.now());
            paymentRepository.save(payment);
            log.info("Payment cancelled: {}", reference);
            return true;
        } catch (Exception e) {
            log.error("Error cancelling payment: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean processRefund(String reference, BigDecimal amount) {
        try {
            Payment payment = paymentRepository.findByTransactionReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            if (!"SUCCESS".equals(payment.getStatus())) {
                log.warn("Cannot refund payment with status: {}", payment.getStatus());
                return false;
            }
            boolean ok = processRefundByMethod(payment, amount);
            if (ok) {
                payment.setStatus("REFUNDED");
                payment.setUpdatedAt(LocalDateTime.now());
                paymentRepository.save(payment);
            }
            return ok;
        } catch (Exception e) {
            log.error("Error processing refund: {}", e.getMessage(), e);
            return false;
        }
    }

    private String generateTransactionReference() {
        return "TXN-" + System.currentTimeMillis() + '-' + UUID.randomUUID().toString().substring(0, 8);
    }

    private Payment createPaymentRecord(PaymentRequest request, Booking booking, String txRef) {
        Payment p = new Payment();
        p.setBooking(booking);
        p.setAmount(request.getAmount());
        p.setPaymentMethod(request.getPaymentMethod());
        p.setStatus("PENDING");
        p.setTransactionReference(txRef);
        p.setCurrency(request.getCurrency());
        p.setDescription(request.getDescription());
        p.setEmail(request.getEmail());
        p.setCustomerName(request.getCustomerName());
        p.setPaymentProvider(determinePaymentProvider(request.getPaymentMethod()));
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    private void ensureTicketPdf(Booking booking) {
        if (booking.getTicketPdfPath() == null || booking.getTicketPdfPath().isBlank()) {
            try {
                String pdf = pdfTicketService.generateTicketPDF(booking);
                booking.setTicketPdfPath(pdf);
            } catch (Exception ex) {
                log.warn("Ticket PDF generation failed: {}", ex.getMessage());
            }
        }
    }

        private void sendTicketEmailIfPossible(Booking booking) {
            try {
                byte[] pdfBytes = null;
                if (booking.getTicketPdfPath() != null) {
                    // assume pdfTicketService can load bytes; if method not present this will be adjusted
                    pdfBytes = pdfTicketService.loadTicketPdfBytes(booking.getTicketPdfPath());
                }
                emailService.sendTicketEmail(booking, pdfBytes);
            } catch (Exception e) {
                log.warn("Failed to send ticket email for booking {}: {}", booking.getId(), e.getMessage());
            }
        }

    private String determinePaymentProvider(String method) {
        return switch (method) { case "STRIPE" -> "STRIPE"; case "CASH" -> "CASH"; default -> "UNKNOWN"; };
    }

    private PaymentResponse processPaymentByMethod(PaymentRequest request, Payment payment) {
        try {
            return switch (request.getPaymentMethod()) {
                case "STRIPE" -> stripePaymentService.processPayment(request, payment);
                case "CASH" -> processCashPayment(request, payment);
                default -> PaymentResponse.error("Unsupported payment method");
            };
        } catch (Exception e) {
            log.error("Error processing payment: {}", e.getMessage(), e);
            if (payment != null && payment.getBooking() != null) {
                eventsPublisher.paymentFailed(payment.getBooking().getId());
            }
            return PaymentResponse.error("Payment processing failed: " + e.getMessage());
        }
    }

    private PaymentResponse processCashPayment(PaymentRequest request, Payment payment) {
        payment.setStatus("SUCCESS");
        payment.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(payment);
        Booking booking = payment.getBooking();
        booking.setPaymentStatus("PAID");
        booking.setStatus("CONFIRMED");
        ensureTicketPdf(booking);
        bookingRepository.save(booking);
        eventsPublisher.bookingConfirmed(booking.getId());
        sendTicketEmailIfPossible(booking);
        return PaymentResponse.success(payment.getId(), payment.getTransactionReference(), payment.getAmount(), payment.getCurrency(), payment.getPaymentMethod());
    }

    private boolean processCallbackByMethod(Payment payment, String callbackData) {
        try {
            return switch (payment.getPaymentMethod()) {
                case "STRIPE" -> stripePaymentService.processCallback(payment, callbackData);
                default -> {
                    log.warn("Unknown payment method for callback: {}", payment.getPaymentMethod());
                    yield false;
                }
            };
        } catch (Exception e) {
            log.error("Error processing callback internal: {}", e.getMessage(), e);
            return false;
        }
    }

    private boolean processRefundByMethod(Payment payment, BigDecimal amount) {
        try {
            return switch (payment.getPaymentMethod()) {
                case "STRIPE" -> stripePaymentService.processRefund(payment, amount);
                default -> {
                    log.warn("Refund not supported for method: {}", payment.getPaymentMethod());
                    yield false;
                }
            };
        } catch (Exception e) {
            log.error("Error processing refund internal: {}", e.getMessage(), e);
            return false;
        }
    }
}
