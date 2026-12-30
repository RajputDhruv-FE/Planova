package com.planova.backend.project.repository;

import com.planova.backend.project.entity.Project;

public record ProjectView(Project project, String role) {
}
