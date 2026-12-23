package com.martecyber.plugins.azure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.martecyber.ares.assets.AssetType;
import com.martecyber.ares.imports.ImportParser;
import com.martecyber.ares.imports.ParseResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static com.martecyber.plugins.azure.AzureAssets.*;

/**
 * Reads the JSON of {@code az account list}, {@code az group list}, {@code az resource list},
 * {@code az role assignment list --all} and {@code az graph query}, telling them apart entry by
 * entry. Each file builds the containers its entries live in, so any of them can be imported on
 * its own and in any order.
 */
public class AzureCliJsonParser implements ImportParser {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern GUID = Pattern.compile("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private enum Kind { ACCOUNT, ROLE_ASSIGNMENT, ARM, UNKNOWN }

    @Override public String getToolId() { return "azure-cli"; }

    @Override public String getFormatId() { return "json"; }

    @Override public String getDisplayName() { return "Azure CLI JSON"; }

    @Override public String[] getSupportedExtensions() { return new String[]{".json"}; }

    @Override
    public boolean validate(byte[] content) {
        try {
            List<JsonNode> entries = entries(JSON.readTree(content));
            return entries.isEmpty() || entries.stream().anyMatch(e -> kind(e) != Kind.UNKNOWN);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public ParseResult parse(byte[] content) throws Exception {
        AzureAssetCollector out = new AzureAssetCollector();
        int unknown = 0;
        for (JsonNode e : entries(JSON.readTree(content))) {
            switch (kind(e)) {
                case ACCOUNT -> account(e, out);
                case ROLE_ASSIGNMENT -> roleAssignment(e, out);
                case ARM -> resource(e, ArmId.parse(text(e, "id")), out);
                case UNKNOWN -> unknown++;
            }
        }
        ParseResult result = out.toResult();
        if (unknown > 0) result.addWarning(unknown + " entries are not Azure subscriptions, resources or role assignments");
        return result;
    }

    /** A list, a single object ({@code az account show}) or a Resource Graph {@code data} page. */
    private static List<JsonNode> entries(JsonNode root) {
        JsonNode list = root.has("data") && root.get("data").isArray() ? root.get("data") : root;
        List<JsonNode> out = new ArrayList<>();
        if (list.isArray()) list.forEach(out::add);
        else out.add(list);
        return out;
    }

    private static Kind kind(JsonNode e) {
        if (text(e, "principalId") != null && text(e, "roleDefinitionName") != null && text(e, "scope") != null) {
            return Kind.ROLE_ASSIGNMENT;
        }
        String id = text(e, "id");
        if (ArmId.parse(id) != null) return Kind.ARM;
        if (id != null && GUID.matcher(id).matches() && text(e, "tenantId") != null) return Kind.ACCOUNT;
        return Kind.UNKNOWN;
    }

    private void account(JsonNode e, AzureAssetCollector out) {
        ArmId subscription = ArmId.parse("/subscriptions/" + text(e, "id"));
        Map<String, Object> meta = out.container(subscription);
        put(meta, "name", text(e, "name"));
        put(meta, "state", text(e, "state"));
        String tenant = text(e, "tenantId").toLowerCase(Locale.ROOT);
        put(meta, "tenantId", tenant);
        out.asset(tenant, AssetType.DIRECTORY);
        out.link(tenant, subscription.identifier(), TENANT_SUBSCRIPTION);
    }

    /** A resource or a resource group. */
    private void resource(JsonNode e, ArmId id, AzureAssetCollector out) {
        Map<String, Object> meta = out.container(id);
        put(meta, "name", text(e, "name"));
        put(meta, "location", text(e, "location"));
        put(meta, "tags", tags(e.get("tags")));
        if (!RESOURCE.equals(id.type())) return;
        put(meta, "resourceType", text(e, "type"));
        put(meta, "sku", text(e.path("sku"), "name"));
        put(meta, "kind", text(e, "kind"));

        JsonNode identity = e.path("identity");
        identity(id, text(identity, "principalId"), null, id.name(), "system-assigned", out);
        identity.path("userAssignedIdentities").fields().forEachRemaining(u -> {
            ArmId own = ArmId.parse(u.getKey());
            identity(id, text(u.getValue(), "principalId"), text(u.getValue(), "clientId"),
                own == null ? null : own.name(), "user-assigned", out);
        });
    }

    private void identity(ArmId resource, String principalId, String clientId, String name, String identityKind,
                          AzureAssetCollector out) {
        if (principalId == null) return;
        String identifier = principalId.toLowerCase(Locale.ROOT);
        Map<String, Object> meta = out.asset(identifier, IDENTITY);
        put(meta, "name", name);
        put(meta, "clientId", clientId);
        put(meta, "identityKind", identityKind);
        put(meta, "principalType", "ServicePrincipal");
        out.link(resource.identifier(), identifier, RESOURCE_IDENTITY);
    }

    private void roleAssignment(JsonNode e, AzureAssetCollector out) {
        String principal = text(e, "principalId").toLowerCase(Locale.ROOT);
        Map<String, Object> meta = out.asset(principal, IDENTITY);
        put(meta, "principalType", text(e, "principalType"));
        String principalName = text(e, "principalName");
        put(meta, "principalName", principalName);
        // A service principal's "name" here is its application id: no use as a title.
        if (principalName != null && !GUID.matcher(principalName).matches()) meta.putIfAbsent("name", principalName);

        String scope = text(e, "scope");
        ArmId target = ArmId.parse(scope);
        out.role(principal, text(e, "roleDefinitionName") + " on " + (target == null ? scope : target.name()));
        // Management group and root scopes have no asset: they stay in the role text.
        if (target == null) return;
        out.container(target);
        out.link(principal, target.identifier(), ROLE_ASSIGNMENT);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isTextual() && !v.asText().isBlank() ? v.asText() : null;
    }

    private static String tags(JsonNode tags) {
        if (tags == null || !tags.isObject()) return null;
        List<String> out = new ArrayList<>();
        tags.fields().forEachRemaining(t -> out.add(t.getKey() + "=" + t.getValue().asText()));
        return out.isEmpty() ? null : String.join("; ", out);
    }

    private static void put(Map<String, Object> meta, String key, String value) {
        if (value != null) meta.put(key, value);
    }
}
