package com.planova.backend.workspace.repository;

import com.planova.backend.workspace.entity.Workspace;

public record WorkspaceView(Workspace workspace, String role) {
}
