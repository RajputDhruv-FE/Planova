package com.planova.backend.auth.dto.response;

public class UserProfileResponse {
    private String id;
    private String name;
    private String email;
    private long version;

    public UserProfileResponse() {
    }

    public UserProfileResponse(String id, String name, String email, long version) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.version = version;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    @Override
    public String toString() {
        return "UserProfileResponse[redacted]";
    }
}
