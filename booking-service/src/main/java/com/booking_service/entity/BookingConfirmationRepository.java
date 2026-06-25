package com.booking_service.entity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

public interface BookingConfirmationRepository extends JpaRepository<BookingConfirmation, Long> {
    boolean existsByDoctorIdAndDateAndTime(long doctorId, LocalDate date, LocalTime time);

    boolean existsByDoctorIdAndDateAndTimeAndStatus(Long id, LocalDate date, LocalTime time, BookingStatus status);
}