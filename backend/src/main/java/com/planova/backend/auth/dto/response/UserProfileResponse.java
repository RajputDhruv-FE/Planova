package com.planova.backend.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public class UserProfileResponse {
    private List<String> authProviders;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Boolean getHasPassword() {
        return authProviders == null ? null : authProviders.contains("PASSWORD");
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public List<String> getAuthProviders() {
        return authProviders;
    }

    public void setAuthProviders(List<String> providers) {
        this.authProviders = List.copyOf(providers);
    }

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
