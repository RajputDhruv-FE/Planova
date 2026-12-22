package com.planova.backend.auth;

import com.planova.backend.config.ModelMapperConfig;
import org.junit.jupiter.api.Test;
import org.modelmapper.ModelMapper;
import org.modelmapper.TypeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MappingPolicyTest {
    public static class Input {
        public String getName() {
            return "Allowed";
        }

        public String getRole() {
            return "Forbidden";
        }
    }

    public static class Output {
        private String name;
        private String role;

        public void setName(String name) {
            this.name = name;
        }

        public void setRole(String role) {
            this.role = role;
        }
    }

    @Test
    void mapsOnlyExplicitFields() {
        ModelMapper mapper = new ModelMapperConfig().modelMapper();
        TypeMap<Input, Output> fields = mapper.createTypeMap(Input.class, Output.class);
        fields.addMapping(Input::getName, Output::setName);
        Output output = fields.map(new Input());
        assertEquals("Allowed", output.name);
        assertNull(output.role);
        fields.addMappings(mapping -> mapping.skip(Output::setRole));
        mapper.validate();
    }
}
