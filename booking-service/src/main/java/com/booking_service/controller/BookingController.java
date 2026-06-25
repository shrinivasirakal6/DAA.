package com.booking_service.controller;

import com.booking_service.client.DoctorClient;
import com.booking_service.client.PatientClient;
import com.booking_service.clientDTOs.Doctor;
import com.booking_service.clientDTOs.DoctorAppointmentSchedule;
import com.booking_service.clientDTOs.Patient;
import com.booking_service.clientDTOs.TimeSlots;
import com.booking_service.entity.BookingConfirmation;
import com.booking_service.entity.BookingConfirmationRepository;
import com.booking_service.entity.BookingStatus;
import com.booking_service.event.BookingEvent;
import com.booking_service.kafka.BookingEventProducer;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/booking")
public class BookingController {

    @Autowired
    private DoctorClient doctorClient;

    @Autowired
    private BookingEventProducer bookingEventProducer;

    @Autowired
    private PatientClient patientClient;
    @Autowired
    private BookingConfirmationRepository bookingConfirmationRepository;

    // Example: http://localhost:8085/api/v1/booking/getdoctor?doctorId=2&patientId=1

    //this method is to check if the docker is available for booking
    @GetMapping("/getdoctor")
    @CircuitBreaker(name = "doctorService", fallbackMethod = "fallBackForgetDoctorById")
    @Retry(name = "doctorService", fallbackMethod = "fallBackForgetDoctorById")
    public String getDoctorById(
            @RequestParam Long doctorId,
            @RequestParam Long patientId,
            @RequestParam LocalDate date,
            @RequestParam LocalTime time

            ) {

        System.out.println("calling doctor service ");
        Patient p = patientClient.getPatientById(patientId);
        Doctor d = doctorClient.getDoctorById(doctorId);

        System.out.println(d.getName());
        System.out.println(p.getName());

        BookingConfirmation bookingConfirmation = new BookingConfirmation();
        bookingConfirmation.setDoctorName(d.getName());
        List<DoctorAppointmentSchedule> appointmentSchedules = d.getAppointmentSchedules();


        for(DoctorAppointmentSchedule app:appointmentSchedules){
            LocalDate localDate = app.getDate();
            if(localDate.isEqual(date)) {
                List<TimeSlots> timeSlots = app.getTimeSlots();
                for (TimeSlots t : timeSlots) {
                    if(t.getTime().equals(time)){
                        boolean b = bookingConfirmationRepository
                                .existsByDoctorIdAndDateAndTimeAndStatus(
                                        d.getId(), localDate, t.getTime(),
                                        BookingStatus.BOOKED);
                        if(b){
                            return "slot already booked try different slot";
                        }
                        System.out.println("Complete Booking");
                    }
                }
            }
        }

        return "Doctor Availability found please make payment to book the slot";
    }

    public String fallBackForgetDoctorById(
             Long doctorId,
             Long patientId,
             LocalDate date,
             LocalTime time,
            Throwable tx

    ){
        return "Doctor Service is currently down";
    }

    @PostMapping("/book")
    @Transactional
    public ResponseEntity<?> bookAppointment(
            @RequestParam Long doctorId,
            @RequestParam Long patientId,
            @RequestParam LocalDate date,
            @RequestParam LocalTime time
    ) {

        // 1. Validate Patient
        Patient p = patientClient.getPatientById(patientId);
        if (p == null) {
            return ResponseEntity.badRequest().body("Patient not found");
        }

        // 2. Validate Doctor
        Doctor d = doctorClient.getDoctorById(doctorId);
        if (d == null) {
            return ResponseEntity.badRequest().body("Doctor not found");
        }

        boolean slotExists = false;

        // 3. Check slot exists
        for (DoctorAppointmentSchedule app : d.getAppointmentSchedules()) {
            if (app.getDate().isEqual(date)) {

                for (TimeSlots t : app.getTimeSlots()) {

                    if (t.getTime().equals(time)) {
                        slotExists = true;

                        // 4. Check already booked

                        boolean alreadyBooked = bookingConfirmationRepository
                                .existsByDoctorIdAndDateAndTimeAndStatus(
                                        d.getId(), date, time, BookingStatus.BOOKED
                                );

                        if (alreadyBooked) {
                            return ResponseEntity.badRequest()
                                    .body("Slot already booked ❌");
                        }

                        // 5. Save booking
                        BookingConfirmation booking = new BookingConfirmation();
                        booking.setDoctorName(d.getName());
                        booking.setPatientName(p.getName());
                        booking.setDate(date);
                        booking.setTime(time);
                        booking.setAddress(d.getAddress());
                        booking.setStatus(BookingStatus.BOOKED);
                        booking.setDoctorId(d.getId());
                        booking.setPatientId(p.getId());

                        bookingConfirmationRepository.save(booking);
                        // produce event in kafka
                        BookingEvent event = new BookingEvent();
                        event.setBookingId(booking.getId());
                        event.setStatus(booking.getStatus().name());
                        event.setPatientPhone("+919731546865"); // from user service ideally
                        event.setDoctorName(booking.getDoctorName());
                        event.setDate(booking.getDate().toString());
                        event.setTime(booking.getTime().toString());

                        bookingEventProducer.sendEvent(event);

                        return ResponseEntity.ok("Booking successful ✅");
                    }
                }
            }
        }

        // 6. If slot not found
        if (!slotExists) {
            return ResponseEntity.badRequest()
                    .body("Slot not available ❌");
        }

        return ResponseEntity.badRequest().body("Booking failed");
    }

    @PostMapping("/cancel")
    public String cancelBooking(
            @RequestParam long bookingId
    ){
        BookingConfirmation booking = bookingConfirmationRepository.findById(bookingId).get();
        booking.setStatus(BookingStatus.CANCELLED);
        bookingConfirmationRepository.save(booking);

        //produce event in kafka
        BookingEvent event = new BookingEvent();
        event.setBookingId(booking.getId());
        event.setStatus("CANCELLED");
        event.setPatientPhone("+919731546865"); // from user service ideally
        event.setDoctorName(booking.getDoctorName());
        event.setDate(booking.getDate().toString());
        event.setTime(booking.getTime().toString());

        bookingEventProducer.sendEvent(event);


        return "booking canceled";
    }

}
