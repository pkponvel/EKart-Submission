package com.ecommerce.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateRendererTest {

    private TemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        renderer = new TemplateRenderer();
    }

    @Test
    void render_replacesPlaceholders() {
        String result = renderer.render("Hello {{name}}", Map.of("name", "John"));
        assertThat(result).isEqualTo("Hello John");
    }

    @Test
    void render_multiplePlaceholders() {
        Map<String, String> vars = Map.of("greeting", "Hi", "name", "Jane", "orderId", "ORD-123");
        String result = renderer.render("{{greeting}} {{name}}, order {{orderId}}", vars);
        assertThat(result).isEqualTo("Hi Jane, order ORD-123");
    }

    @Test
    void render_missingKey() {
        String result = renderer.render("Hello {{name}}, your code is {{code}}", Map.of("name", "John"));
        assertThat(result).isEqualTo("Hello John, your code is {{code}}");
    }

    @Test
    void render_emptyTemplate() {
        String result = renderer.render("", Map.of("name", "John"));
        assertThat(result).isEqualTo("");
    }

    @Test
    void render_noPlaceholders() {
        String result = renderer.render("Plain text message", Map.of("name", "John"));
        assertThat(result).isEqualTo("Plain text message");
    }

    @Test
    void render_nullTemplate() {
        String result = renderer.render(null, Map.of("name", "John"));
        assertThat(result).isNull();
    }

    @Test
    void render_nullValueInMap() {
        Map<String, String> vars = new HashMap<>();
        vars.put("name", null);
        String result = renderer.render("Hello {{name}}", vars);
        assertThat(result).isEqualTo("Hello ");
    }
}
