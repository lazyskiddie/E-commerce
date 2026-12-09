package com.ecom.ProductService.events;

import tools.jackson.databind.json.JsonMapper;

// Tiny JSON helper so topics carry plain JSON strings (easy to read in any Kafka UI / console consumer)
public final class EventJson {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private EventJson() {
    }

    public static String toJson(Object event) {
        return MAPPER.writeValueAsString(event);
    }

    public static <T> T fromJson(String json, Class<T> type) {
        return MAPPER.readValue(json, type);
    }
}