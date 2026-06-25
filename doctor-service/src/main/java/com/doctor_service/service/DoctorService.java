package com.doctor_service.service;

import com.doctor_service.dto.SearchResultDto;
import com.doctor_service.entity.Doctor;
import com.doctor_service.entity.DoctorAppointmentSchedule;
import com.doctor_service.entity.TimeSlots;
import com.doctor_service.repository.DoctorRepository;
import com.doctor_service.repository.TimeSlotsRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final TimeSlotsRepository timeSlotsRepository;
    private final S3Service s3Service;

    public DoctorService(DoctorRepository doctorRepository,
                         TimeSlotsRepository timeSlotsRepository, S3Service s3Service) {
        this.doctorRepository = doctorRepository;
        this.timeSlotsRepository = timeSlotsRepository;
        this.s3Service = s3Service;
    }

//    @Cacheable(value = "doctorSearch", key = "#specialization + '_' + #areaName")
    public List<SearchResultDto> searchDoctors(String specialization, String areaName) {

        LocalDate today = LocalDate.now();
        List<SearchResultDto> result = new ArrayList<>();

        List<Doctor> doctors =
                doctorRepository.findBySpecializationAndArea(specialization, areaName);

        for (Doctor doctor : doctors) {

            SearchResultDto dto = new SearchResultDto();

            List<LocalDate> validDates = new ArrayList<>();
            List<LocalTime> allTimeSlots = new ArrayList<>();

            List<DoctorAppointmentSchedule> schedules = doctor.getAppointmentSchedules();

            for (DoctorAppointmentSchedule schedule : schedules) {

                LocalDate scheduleDate = schedule.getDate();
                LocalTime now = LocalTime.now();

                List<TimeSlots> timeSlots =
                        timeSlotsRepository.getAllTimeSlots(schedule.getId());

                for (TimeSlots ts : timeSlots) {

                    LocalTime slotTime = ts.getTime();

                    if (scheduleDate.isEqual(today)) {
                        if (!slotTime.isBefore(now)) {
                            allTimeSlots.add(slotTime);
                            validDates.add(scheduleDate);
                        }
                    } else if (scheduleDate.isAfter(today)) {
                        allTimeSlots.add(slotTime);
                        validDates.add(scheduleDate);
                    }
                }
            }

            dto.setDoctorId(doctor.getId());
            dto.setName(doctor.getName());
            dto.setArea(doctor.getArea().getName());
            dto.setCity(doctor.getCity().getName());
            dto.setQualification(doctor.getQualification());
            dto.setSpecialization(doctor.getSpecialization());
            dto.setDates(validDates);
            dto.setTimeSlots(allTimeSlots);
            dto.setImageUrl(doctor.getUrl());

            result.add(dto);
        }
        return result;
    }

//    @Cacheable(value = "doctorById", key = "#id")
    public Doctor getDoctorById(long id) {
        return doctorRepository.findById(id).get();
    }

//    @Cacheable(
//            value = "doctorPageSearch",
//            key = "#specialization + '_' + #city + '_' + #page + '_' + #size + '_' + #sortBy + '_' + #sortDir"
//    )
    public Page<Doctor> searchBySpecializationAndCity(
            String specialization,
            String city,
            Pageable pageable
    ) {
        return doctorRepository.searchDoctors(
                specialization,
                city,
                pageable
        );
    }

    public String uploadAndUpdateDoctorImage(Long doctorId, MultipartFile file) throws IOException {
        // 1. Fetch the doctor from the database
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new RuntimeException("Doctor not found with ID: " + doctorId));

        // 2. Upload the file to S3
        String imageUrl = s3Service.uploadFile(doctorId, file);

        // 3. Update the Doctor entity's URL field
        doctor.setUrl(imageUrl);

        // 4. Save the updated entity back to the database
        doctorRepository.save(doctor);

        // 5. Return the new URL
        return imageUrl;
    }
}
