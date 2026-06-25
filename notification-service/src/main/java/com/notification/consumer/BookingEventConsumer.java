package com.notification.consumer;

import com.notification.event.BookingEvent;
import com.notification.server.SmsService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class BookingEventConsumer {

    private final SmsService smsService;

    public BookingEventConsumer(SmsService smsService) {
        this.smsService = smsService;
    }

    @KafkaListener(topics = "booking-events")
    public void consume(BookingEvent event){

        String message = buildMessage(event);

        System.out.println(event.toString());
        smsService.sendSms(event.getPatientPhone(), message);
        System.out.println(message);
    }

    private String buildMessage(BookingEvent event) {

        if ("BOOKED".equals(event.getStatus())) {
            return "Appointment CONFIRMED with Dr. " + event.getDoctorName() +
                    " on " + event.getDate() + " at " + event.getTime();
        }

        if ("CANCELLED".equals(event.getStatus())) {
            return "Appointment CANCELLED with Dr. " + event.getDoctorName() +
                    " on " + event.getDate() + " at " + event.getTime();
        }

        return "Appointment updated";
    }
}
