package com.doctor_service.controller;

import com.doctor_service.dto.SearchResultDto;
import com.doctor_service.entity.Doctor;
import com.doctor_service.service.DoctorService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/doctor")
public class SearchController {

    private final DoctorService doctorService;

    public SearchController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<SearchResultDto>> searchDoctors(
            @RequestParam String specialization,
            @RequestParam String areaName
    ) {
        return ResponseEntity.ok(
                doctorService.searchDoctors(specialization, areaName)
        );
    }

    @GetMapping("/getdoctorbyid")
    public Doctor getDoctorById(@RequestParam long id) {
        return doctorService.getDoctorById(id);
    }

    @GetMapping("/bySpecializationAndCity")
    public Page<Doctor> searchBySpecializationAndCity(
            @RequestParam String specialization,
            @RequestParam String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "experience") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {

        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return doctorService.searchBySpecializationAndCity(
                specialization,
                city,
                pageable
        );
    }

    @PostMapping("/{id}/image")
    public ResponseEntity<Map<String, String>> uploadDoctorImage(
            @PathVariable("id") Long doctorId,
            @RequestParam("file") MultipartFile file) {

        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Please select a file to upload."));
            }

            // Call the new method in your DoctorService
            String imageUrl = doctorService.uploadAndUpdateDoctorImage(doctorId, file);

            Map<String, String> response = new HashMap<>();
            response.put("message", "Image uploaded successfully");
            response.put("imageUrl", imageUrl);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            // In a real application, you'd want to use a GlobalExceptionHandler here
            e.printStackTrace();
            return ResponseEntity.internalServerError().body(Map.of("error", "Failed to upload image: " + e.getMessage()));
        }
    }
}
