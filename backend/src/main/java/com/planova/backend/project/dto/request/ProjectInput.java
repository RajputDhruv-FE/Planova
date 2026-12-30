package com.planova.backend.project.dto.request;

import tools.jackson.databind.JsonNode;

public class ProjectInput {
    private JsonNode name;
    private JsonNode description;
    private JsonNode startDate;
    private JsonNode targetDeadline;
    private JsonNode version;

    public ProjectInput() {
    }

    public JsonNode getName() {
        return name;
    }

    public void setName(JsonNode name) {
        this.name = name;
    }

    public JsonNode getDescription() {
        return description;
    }

    public void setDescription(JsonNode description) {
        this.description = description;
    }

    public JsonNode getStartDate() {
        return startDate;
    }

    public void setStartDate(JsonNode startDate) {
        this.startDate = startDate;
    }

    public JsonNode getTargetDeadline() {
        return targetDeadline;
    }

    public void setTargetDeadline(JsonNode targetDeadline) {
        this.targetDeadline = targetDeadline;
    }

    public JsonNode getVersion() {
        return version;
    }

    public void setVersion(JsonNode version) {
        this.version = version;
    }
}
