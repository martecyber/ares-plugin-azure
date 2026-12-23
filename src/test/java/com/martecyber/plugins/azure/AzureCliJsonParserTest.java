package com.martecyber.plugins.azure;

import com.martecyber.ares.assets.AssetLinkSpec;
import com.martecyber.ares.imports.ParseResult;
import com.martecyber.ares.imports.ParsedAsset;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class AzureCliJsonParserTest {

    private static final String SUB = "/subscriptions/11111111-2222-3333-4444-555555555555";
    private static final String APIM = SUB + "/resourcegroups/rg-apim/providers/microsoft.apimanagement/service/contoso-apim";

    private final AzureCliJsonParser parser = new AzureCliJsonParser();

    private ParseResult parse(String fixture) throws Exception {
        byte[] content = getClass().getResourceAsStream("/" + fixture).readAllBytes();
        assertTrue(parser.validate(content));
        ParseResult result = parser.parse(content);
        assertEveryLinkIsDeclaredAndHasBothEnds(result);
        return result;
    }

    private static Map<String, Object> meta(ParseResult result, String identifier) {
        return result.getAssets().stream().filter(a -> a.getIdentifier().equals(identifier))
            .findFirst().orElseThrow(() -> new AssertionError("no asset " + identifier)).getMetadata();
    }

    private static List<String> links(ParseResult result) {
        return result.getLinks().stream()
            .map(l -> l.getFromIdentifier() + " " + l.getLinkType() + " " + l.getToIdentifier()).toList();
    }

    private static void assertEveryLinkIsDeclaredAndHasBothEnds(ParseResult result) {
        var specs = new AzureAssetTypes().assetLinks().stream()
            .collect(Collectors.toMap(AssetLinkSpec::key, s -> s));
        var types = result.getAssets().stream()
            .collect(Collectors.toMap(ParsedAsset::getIdentifier, ParsedAsset::getType));
        for (var l : result.getLinks()) {
            var spec = specs.get(l.getLinkType());
            assertNotNull(spec, l.getLinkType());
            assertTrue(spec.fromTypes().contains(types.get(l.getFromIdentifier())), links(result).toString());
            assertTrue(spec.toTypes().contains(types.get(l.getToIdentifier())), links(result).toString());
        }
    }

    @Test
    void resourcesBringTheirContainersAndIdentities() throws Exception {
        ParseResult r = parse("resource-list.json");

        assertEquals("Developer", meta(r, APIM).get("sku"));
        assertEquals("env=prod", meta(r, APIM).get("tags"));
        assertTrue(links(r).contains(SUB + " azure_subscription_group " + SUB + "/resourcegroups/rg-apim"));
        assertTrue(links(r).contains(SUB + "/resourcegroups/rg-apim azure_group_resource " + APIM));
        assertTrue(links(r).contains(APIM + " azure_resource_identity bbbbbbbb-0000-0000-0000-000000000002"));
        assertEquals("apim-id", meta(r, "cccccccc-0000-0000-0000-000000000003").get("name"));
        String server = SUB + "/resourcegroups/rg-apim/providers/microsoft.sql/servers/sql1";
        assertEquals("Microsoft.Sql/servers", meta(r, server).get("resourceType"));
        assertTrue(links(r).contains(server + " azure_resource_child " + server + "/databases/db1"));
    }

    @Test
    void accountsNameTheSubscriptionAndItsTenant() throws Exception {
        ParseResult r = parse("account-list.json");

        assertEquals("Producción", meta(r, SUB).get("name"));
        assertEquals(List.of("aaaaaaaa-0000-0000-0000-000000000001 azure_tenant_subscription " + SUB), links(r));
    }

    @Test
    void rolesAreGatheredOnTheIdentity() throws Exception {
        ParseResult r = parse("role-assignments.json");

        var apimIdentity = meta(r, "bbbbbbbb-0000-0000-0000-000000000002");
        assertEquals("Contributor on RG-Apim; Reader on 11111111-2222-3333-4444-555555555555", apimIdentity.get("roles"));
        assertNull(apimIdentity.get("name"));
        var user = meta(r, "eeeeeeee-0000-0000-0000-000000000005");
        assertEquals("ana@contoso.com", user.get("name"));
        assertEquals("Owner on /providers/Microsoft.Management/managementGroups/root", user.get("roles"));
        assertEquals(2, links(r).stream().filter(l -> l.contains("azure_role_assignment")).count());
    }

    @Test
    void refusesOtherJson() {
        assertFalse(parser.validate("[{\"host\":\"example.com\"}]".getBytes(StandardCharsets.UTF_8)));
        assertFalse(parser.validate("not json".getBytes(StandardCharsets.UTF_8)));
    }
}
