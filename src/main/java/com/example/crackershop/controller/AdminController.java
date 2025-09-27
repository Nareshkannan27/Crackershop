package com.example.crackershop.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @PostMapping("/uploadLogo")
    public ResponseEntity<String> uploadLogo(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body("No file selected");
            }

            // Upload directory (same as your uploads/images/)
            String uploadDir = System.getProperty("user.dir") + "/uploads/images/";
            File dir = new File(uploadDir);
            if (!dir.exists()) dir.mkdirs();

            // Always save as "logo.jpg"
            File dest = new File(uploadDir + "logo.jpg");

            // Delete old if exists
            if (dest.exists()) dest.delete();

            // Save new
            file.transferTo(dest);

            return ResponseEntity.ok("Logo updated successfully");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Failed to upload logo: " + e.getMessage());
        }
    }
}

