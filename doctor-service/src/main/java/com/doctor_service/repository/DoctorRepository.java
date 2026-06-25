package com.doctor_service.repository;

import com.doctor_service.entity.Doctor;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    // Search by specialization + city name (case-insensitive)
    @Query("SELECT d FROM Doctor d " +
            "WHERE LOWER(d.specialization) = LOWER(:specialization) " +
            "AND LOWER(d.area.name) = LOWER(:areaName)")
    List<Doctor> findBySpecializationAndArea(@Param("specialization") String specialization,
                                             @Param("areaName") String areaName);

    //implement pagination methods too

    @Query("""
    SELECT DISTINCT d
    FROM Doctor d
    JOIN d.appointmentSchedules s
    JOIN s.timeSlots ts
    WHERE LOWER(d.specialization) LIKE LOWER(CONCAT('%', :specialization, '%'))
      AND LOWER(d.city.name) LIKE LOWER(CONCAT('%', :city, '%'))
      
""")
    Page<Doctor> searchDoctors(
            @Param("specialization") String specialization,
            @Param("city") String city,
            Pageable pageable
    );

}