package com.vistula.aitasks.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class InfoController {

    private final List<String> studentIds;

    public InfoController(@Value("${app.info.student-ids}") List<String> studentIds) {
        this.studentIds = studentIds;
    }

    // public: quick check that the deployment is alive
    @GetMapping("/api/info")
    public Map<String, Object> info() {
        return Map.of("application", "AI Task Manager", "version", "1.0.0", "studentIds", studentIds);
    }
}
