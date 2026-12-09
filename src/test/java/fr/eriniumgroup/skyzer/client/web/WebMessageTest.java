package fr.eriniumgroup.skyzer.client.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebMessageTest {

    @Test
    void messageValide() {
        assertTrue(WebMessage.parse("{\"a\":\"buy\",\"p\":{\"id\":3}}").isPresent());
        assertTrue(WebMessage.parse("{\"a\":\"buy\"}").isPresent());
    }

    @Test
    void messagesRefuses() {
        assertTrue(WebMessage.parse(null).isEmpty());
        assertTrue(WebMessage.parse("{\"a\":\"" + "x".repeat(32_769) + "\"}").isEmpty());
        assertTrue(WebMessage.parse("[]").isEmpty());
        assertTrue(WebMessage.parse("{\"a\":5}").isEmpty());
        assertTrue(WebMessage.parse("{\"a\":\"\"}").isEmpty());
        assertTrue(WebMessage.parse("{\"a\":\"BUY\"}").isEmpty());
        assertTrue(WebMessage.parse("{\"a\":\"buy\",\"p\":[1]}").isEmpty());
        assertTrue(WebMessage.parse("{\"a\":\"x\"} y").isEmpty());
    }
}
