package com.martecyber.plugins.azure;

import com.martecyber.ares.assets.AssetFieldSpec;
import com.martecyber.ares.assets.AssetLinkSpec;
import com.martecyber.ares.assets.AssetLinkSpec.ScopePropagation;
import com.martecyber.ares.assets.AssetType;
import com.martecyber.ares.assets.AssetTypeProvider;
import com.martecyber.ares.assets.AssetTypeSpec;

import java.util.List;
import java.util.Set;

import static com.martecyber.plugins.azure.AzureAssets.*;

public class AzureAssetTypes implements AssetTypeProvider {

    @Override
    public List<AssetTypeSpec> assetTypes() {
        return List.of(
            type(SUBSCRIPTION, "AZSUB", "Azure subscription", "pi-briefcase", "#2b88d8",
                field("subscriptionId", "Subscription ID"), field("state", "State"), field("tenantId", "Tenant ID")),
            type(RESOURCE_GROUP, "AZRG", "Azure resource group", "pi-folder-open", "#4aa0e6",
                field("location", "Location"), field("tags", "Tags")),
            type(RESOURCE, "AZRES", "Azure resource", "pi-cloud", "#0078d4",
                field("resourceType", "Resource type"), field("location", "Location"), field("sku", "SKU"),
                field("kind", "Kind"), field("tags", "Tags")),
            type(IDENTITY, "AZID", "Azure identity", "pi-id-card", "#8a6fd8",
                field("principalType", "Principal type"), field("identityKind", "Identity kind"),
                field("principalName", "Principal name"), field("clientId", "Client ID"), field("roles", "Roles")));
    }

    @Override
    public List<AssetLinkSpec> assetLinks() {
        return List.of(
            link(TENANT_SUBSCRIPTION, "Has subscription", AssetType.DIRECTORY, SUBSCRIPTION, ScopePropagation.FORWARD),
            link(SUBSCRIPTION_GROUP, "Contains resource group", SUBSCRIPTION, RESOURCE_GROUP, ScopePropagation.FORWARD),
            link(SUBSCRIPTION_RESOURCE, "Contains", SUBSCRIPTION, RESOURCE, ScopePropagation.FORWARD),
            link(GROUP_RESOURCE, "Contains resource", RESOURCE_GROUP, RESOURCE, ScopePropagation.FORWARD),
            link(RESOURCE_CHILD, "Child resource", RESOURCE, RESOURCE, ScopePropagation.FORWARD),
            link(RESOURCE_IDENTITY, "Runs as", RESOURCE, IDENTITY, ScopePropagation.FORWARD),
            link(RESOURCE_DOMAIN, "Served via domain", RESOURCE, AssetType.DOMAIN, ScopePropagation.BOTH),
            link(RESOURCE_IP, "Has IP", RESOURCE, AssetType.IP, ScopePropagation.BOTH),
            link(RESOURCE_WEBAPP, "Exposes web application", RESOURCE, AssetType.WEB_APPLICATION, ScopePropagation.BOTH),
            link(RESOURCE_NETWORK, "Attached to network", RESOURCE, AssetType.NETWORK, ScopePropagation.NONE),
            new AssetLinkSpec(ROLE_ASSIGNMENT, "Has role on", Set.of(IDENTITY),
                Set.of(SUBSCRIPTION, RESOURCE_GROUP, RESOURCE), ScopePropagation.NONE),
            link(IDENTITY_CREDENTIAL, "Has credential", IDENTITY, AssetType.CREDENTIAL, ScopePropagation.NONE));
    }

    private static AssetTypeSpec type(String key, String code, String label, String icon, String color,
                                      AssetFieldSpec... fields) {
        return new AssetTypeSpec(key, code, label, icon, color, true, "name", List.of(fields));
    }

    private static AssetFieldSpec field(String key, String label) {
        return new AssetFieldSpec(key, label);
    }

    private static AssetLinkSpec link(String key, String label, String from, String to, ScopePropagation propagation) {
        return new AssetLinkSpec(key, label, Set.of(from), Set.of(to), propagation);
    }
}
