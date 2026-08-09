package com.automarriage.draft;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public final class ApplicationPayloadCodec {
  private final ObjectMapper objectMapper;

  public ApplicationPayloadCodec(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public String encode(ApplicationPayload payload) {
    var root = objectMapper.createObjectNode();
    root.put("schemaVersion", ApplicationDraft.CURRENT_SCHEMA_VERSION);
    var draft = objectMapper.valueToTree(payload.draft());
    if (draft instanceof ObjectNode object) {
      object.remove("schemaVersion");
    }
    root.set("draft", draft);
    root.set("retainedLegacy", objectMapper.valueToTree(payload.retainedLegacy()));
    try {
      return objectMapper.writeValueAsString(root);
    } catch (JsonProcessingException exception) {
      throw new DraftSchemaCompatibilityException("Unable to encode application draft", exception);
    }
  }

  public ApplicationPayload decode(String json) {
    final JsonNode parsed;
    try {
      parsed = objectMapper.readTree(json);
    } catch (JsonProcessingException exception) {
      throw new DraftSchemaCompatibilityException("Invalid application draft JSON", exception);
    }
    if (!(parsed instanceof ObjectNode root)) {
      throw new DraftSchemaCompatibilityException("Application draft payload must be a JSON object");
    }
    return root.has("schemaVersion") ? decodeEnvelope(root) : decodePrototype(root);
  }

  private ApplicationPayload decodeEnvelope(ObjectNode root) {
    int version = root.path("schemaVersion").asInt(-1);
    if (version != ApplicationDraft.CURRENT_SCHEMA_VERSION) {
      throw new DraftSchemaCompatibilityException("Unsupported draft schema version: " + version);
    }
    if (!(root.get("draft") instanceof ObjectNode draftNode)) {
      throw new DraftSchemaCompatibilityException("Versioned payload is missing draft content");
    }
    var normalizedDraft = draftNode.deepCopy();
    normalizedDraft.put("schemaVersion", version);
    try {
      var draft = objectMapper.treeToValue(normalizedDraft, ApplicationDraft.class);
      Map<String, JsonNode> retained = root.has("retainedLegacy")
          ? objectMapper.convertValue(root.get("retainedLegacy"), objectMapper.getTypeFactory()
              .constructMapType(LinkedHashMap.class, String.class, JsonNode.class))
          : Map.of();
      return new ApplicationPayload(draft, retained);
    } catch (JsonProcessingException | IllegalArgumentException exception) {
      throw new DraftSchemaCompatibilityException("Invalid versioned application draft", exception);
    }
  }

  private ApplicationPayload decodePrototype(ObjectNode root) {
    var retained = new LinkedHashMap<String, JsonNode>();
    root.fields().forEachRemaining(entry -> retained.put(entry.getKey(), entry.getValue().deepCopy()));

    PartyDraft bride = party(root, retained, "bride");
    PartyDraft groom = party(root, retained, "groom");
    LocalDate marriageDate = date(root, retained, "marriageDate");
    String venue = text(root, retained, "venue");
    String place = text(root, retained, "address");
    List<WitnessDraft> witnesses = witnesses(root, retained);
    MarriageDetailsDraft marriage = marriageDate == null && venue == null && place == null
        ? null : new MarriageDetailsDraft(marriageDate, place, venue, null, null);
    var draft = new ApplicationDraft(ApplicationDraft.CURRENT_SCHEMA_VERSION, null, bride, groom,
        marriage, witnesses, DraftProgress.empty());
    return new ApplicationPayload(draft, retained);
  }

  private PartyDraft party(ObjectNode root, Map<String, JsonNode> retained, String prefix) {
    String name = text(root, retained, prefix + "Name");
    LocalDate birth = date(root, retained, prefix + "DateOfBirth");
    return name == null && birth == null ? null : new PartyDraft(name, birth, null, null, null);
  }

  private String text(ObjectNode root, Map<String, JsonNode> retained, String key) {
    JsonNode value = root.get(key);
    if (value == null || value.isNull()) {
      return null;
    }
    if (!value.isTextual()) {
      return null;
    }
    retained.remove(key);
    return value.textValue();
  }

  private LocalDate date(ObjectNode root, Map<String, JsonNode> retained, String key) {
    String value = text(root, retained, key);
    if (value == null) {
      return null;
    }
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException exception) {
      throw new DraftSchemaCompatibilityException("Invalid legacy date for key: " + key, exception);
    }
  }

  private List<WitnessDraft> witnesses(ObjectNode root, Map<String, JsonNode> retained) {
    JsonNode value = root.get("witnesses");
    if (value == null || !value.isArray()) {
      return List.of();
    }
    var mapped = new ArrayList<WitnessDraft>();
    for (JsonNode witness : value) {
      if (!(witness instanceof ObjectNode object)) {
        return List.of();
      }
      String name = firstText(object, "legalName", "name");
      if (name == null) {
        return List.of();
      }
      UUID id = null;
      if (object.path("id").isTextual()) {
        try {
          id = UUID.fromString(object.path("id").textValue());
        } catch (IllegalArgumentException ignored) {
          return List.of();
        }
      }
      mapped.add(new WitnessDraft(id, name, nullableText(object, "mobileNumber"), null, null));
    }
    retained.remove("witnesses");
    return List.copyOf(mapped);
  }

  private String firstText(ObjectNode object, String... keys) {
    for (String key : keys) {
      String value = nullableText(object, key);
      if (value != null) {
        return value;
      }
    }
    return null;
  }

  private String nullableText(ObjectNode object, String key) {
    JsonNode value = object.get(key);
    return value != null && value.isTextual() ? value.textValue() : null;
  }
}
