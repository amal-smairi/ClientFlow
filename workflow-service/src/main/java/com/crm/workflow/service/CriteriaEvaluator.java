package com.crm.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

/** A bounded, data-only condition tree. Expressions are never executed as code. */
@Component
public class CriteriaEvaluator {
    private final ObjectMapper mapper;
    private static final Set<String> OPERATORS = new HashSet<>(Arrays.asList(
            "EQ", "NE", "GT", "GTE", "LT", "LTE", "CONTAINS", "STARTS_WITH", "IN", "IS_EMPTY", "IS_NOT_EMPTY"));
    public CriteriaEvaluator(ObjectMapper mapper) { this.mapper = mapper.copy(); }

    public void validate(String expression) { if (expression != null && !expression.trim().isEmpty()) validateNode(parse(expression), 0); }
    public boolean matches(String expression, Map<String, Object> data) {
        if (expression == null || expression.trim().isEmpty()) return true;
        JsonNode node = parse(expression); validateNode(node, 0);
        return evaluate(node, data == null ? Collections.emptyMap() : data);
    }
    private JsonNode parse(String value) {
        if (value.length() > 20000) throw new IllegalArgumentException("Condition exceeds 20,000 characters");
        try { return mapper.readTree(value); }
        catch (Exception ex) { throw new IllegalArgumentException("Condition must be a valid JSON criteria tree"); }
    }
    private String operator(JsonNode node) {
        String value = node.path("operator").asText(node.path("op").asText()).toUpperCase(Locale.ROOT);
        switch (value) { case "==": case "=": return "EQ"; case "!=": return "NE"; case ">": return "GT";
            case ">=": return "GTE"; case "<": return "LT"; case "<=": return "LTE"; default: return value; }
    }
    private void validateNode(JsonNode node, int depth) {
        if (depth > 8 || node == null || !node.isObject()) throw new IllegalArgumentException("Invalid condition tree or depth exceeds 8");
        String op = operator(node);
        if ("AND".equals(op) || "OR".equals(op)) {
            JsonNode children = node.get("conditions");
            if (children == null || !children.isArray() || children.size() == 0 || children.size() > 50)
                throw new IllegalArgumentException("AND/OR requires 1 to 50 conditions");
            for (JsonNode child : children) validateNode(child, depth + 1);
            return;
        }
        if (!OPERATORS.contains(op)) throw new IllegalArgumentException("Unsupported condition operator: " + op);
        if (!node.path("field").isTextual() || !node.path("field").asText().matches("[A-Za-z][A-Za-z0-9_.]{0,99}"))
            throw new IllegalArgumentException("Condition field must be a field path");
        if (!op.startsWith("IS_") && (!node.has("value") || node.get("value").isNull())) throw new IllegalArgumentException("Condition value is required");
        if ("IN".equals(op) && (!node.get("value").isArray() || node.get("value").size() > 100))
            throw new IllegalArgumentException("IN requires an array of at most 100 values");
        if (!op.startsWith("IS_") && !"IN".equals(op) && !node.get("value").isValueNode()) throw new IllegalArgumentException("Scalar condition values cannot be objects or arrays");
        if ("IN".equals(op)) for(JsonNode item:node.get("value")) if(!item.isValueNode()||item.isNull())throw new IllegalArgumentException("IN values must be non-null scalars");
        if (Arrays.asList("CONTAINS","STARTS_WITH").contains(op) && !node.get("value").isTextual())throw new IllegalArgumentException("Text operators require a string value");
        String type = node.path("type").asText("AUTO").toUpperCase(Locale.ROOT);
        if (!Arrays.asList("AUTO", "STRING", "NUMBER", "DATE", "BOOLEAN").contains(type)) throw new IllegalArgumentException("Unknown condition type");
        if ("NUMBER".equals(type) && node.has("value") && !"IN".equals(op)) number(node.get("value").asText());
        if ("DATE".equals(type) && node.has("value") && !"IN".equals(op)) date(node.get("value").asText());
        if ("BOOLEAN".equals(type) && node.has("value") && !Arrays.asList("true", "false").contains(node.get("value").asText().toLowerCase(Locale.ROOT)))
            throw new IllegalArgumentException("Boolean value must be true or false");
        if ("IN".equals(op)) for(JsonNode item:node.get("value")){if("NUMBER".equals(type))number(item.asText());if("DATE".equals(type))date(item.asText());}
        if ("AUTO".equals(type) && Arrays.asList("GT","GTE","LT","LTE").contains(op))number(node.get("value").asText());
        if (Arrays.asList("GT", "GTE", "LT", "LTE").contains(op) && ("STRING".equals(type) || "BOOLEAN".equals(type)))
            throw new IllegalArgumentException("Ordering requires NUMBER, DATE, or AUTO");
    }
    private boolean evaluate(JsonNode node, Map<String, Object> data) {
        String op = operator(node);
        if ("AND".equals(op)) { for (JsonNode child : node.get("conditions")) if (!evaluate(child, data)) return false; return true; }
        if ("OR".equals(op)) { for (JsonNode child : node.get("conditions")) if (evaluate(child, data)) return true; return false; }
        Object actual = field(data, node.get("field").asText());
        boolean empty = actual == null || actual.toString().trim().isEmpty() || (actual instanceof Collection && ((Collection<?>) actual).isEmpty());
        if ("IS_EMPTY".equals(op)) return empty;
        if ("IS_NOT_EMPTY".equals(op)) return !empty;
        if (actual == null) return false;
        JsonNode expected = node.get("value");
        String type = node.path("type").asText("AUTO").toUpperCase(Locale.ROOT);
        if ("CONTAINS".equals(op)) return actual.toString().contains(expected.asText());
        if ("STARTS_WITH".equals(op)) return actual.toString().startsWith(expected.asText());
        if ("IN".equals(op)) { for (JsonNode item : expected) if (equal(actual, item, type)) return true; return false; }
        if ("EQ".equals(op)) return equal(actual, expected, type);
        if ("NE".equals(op)) return !equal(actual, expected, type);
        try {
            int comparison = "DATE".equals(type) ? date(actual.toString()).compareTo(date(expected.asText())) : number(actual.toString()).compareTo(number(expected.asText()));
            switch (op) { case "GT": return comparison > 0; case "GTE": return comparison >= 0; case "LT": return comparison < 0; case "LTE": return comparison <= 0; default: return false; }
        } catch (IllegalArgumentException ex) { return false; }
    }
    private boolean equal(Object actual, JsonNode expected, String type) {
        try {
            if ("NUMBER".equals(type) || ("AUTO".equals(type) && (actual instanceof Number || expected.isNumber())))
                return number(actual.toString()).compareTo(number(expected.asText())) == 0;
            if ("DATE".equals(type)) return date(actual.toString()).equals(date(expected.asText()));
            if ("BOOLEAN".equals(type) || expected.isBoolean()) return actual.toString().equalsIgnoreCase(expected.asText());
            return actual.toString().equals(expected.asText());
        } catch (IllegalArgumentException ex) { return false; }
    }
    private Object field(Map<String, Object> data, String path) {
        Object value = data;
        for (String part : path.split("\\.")) {
            if (!(value instanceof Map)) return null;
            value = ((Map<?, ?>) value).get(part);
        }
        return value;
    }
    private BigDecimal number(String value) {
        try { return new BigDecimal(value); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("Expected a numeric condition value"); }
    }
    private Instant date(String value) {
        try { return Instant.parse(value); } catch (DateTimeParseException ignored) { }
        try { return OffsetDateTime.parse(value).toInstant(); } catch (DateTimeParseException ignored) { }
        try { return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC); } catch (DateTimeParseException ignored) { }
        try { return LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC); }
        catch (DateTimeParseException ex) { throw new IllegalArgumentException("Expected an ISO date or timestamp"); }
    }
}
