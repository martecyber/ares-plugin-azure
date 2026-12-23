package com.martecyber.plugins.azure;

import com.martecyber.ares.imports.ParseResult;
import com.martecyber.ares.imports.ParsedAsset;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static com.martecyber.plugins.azure.AzureAssets.*;

/**
 * Gathers what a parser finds, one entry per asset however many times it is mentioned. Public so
 * that dependent plugins hang their own assets from the same subscription/group/resource tree.
 */
public final class AzureAssetCollector {

    private record Key(String identifier, String type) {}
    private record Link(String from, String to, String type) {}

    private final Map<Key, Map<String, Object>> assets = new LinkedHashMap<>();
    private final Set<Link> links = new LinkedHashSet<>();
    private final Map<String, Set<String>> roles = new LinkedHashMap<>();

    /** The metadata of an asset, adding it if new. Values put there end up on the asset. */
    public Map<String, Object> asset(String identifier, String type) {
        return assets.computeIfAbsent(new Key(identifier, type), k -> new LinkedHashMap<>());
    }

    /** As {@link #asset} for a subscription, group or resource, together with everything that
     *  contains it. */
    public Map<String, Object> container(ArmId id) {
        Map<String, Object> meta = asset(id.identifier(), id.type());
        if (SUBSCRIPTION.equals(id.type())) {
            meta.put("subscriptionId", id.name().toLowerCase(java.util.Locale.ROOT));
            return meta;
        }
        // Only a fallback: the entry's own name wins, and replaces this one.
        meta.putIfAbsent("name", id.name());
        if (RESOURCE.equals(id.type())) meta.putIfAbsent("resourceType", id.resourceType());
        ArmId parent = id.parent();
        container(parent);
        String type = switch (parent.type()) {
            case SUBSCRIPTION -> RESOURCE_GROUP.equals(id.type()) ? SUBSCRIPTION_GROUP : SUBSCRIPTION_RESOURCE;
            case RESOURCE_GROUP -> GROUP_RESOURCE;
            default -> RESOURCE_CHILD;
        };
        link(parent.identifier(), id.identifier(), type);
        return meta;
    }

    public void link(String from, String to, String type) {
        links.add(new Link(from, to, type));
    }

    void role(String principal, String role) {
        roles.computeIfAbsent(principal, k -> new LinkedHashSet<>()).add(role);
    }

    public ParseResult toResult() {
        roles.forEach((principal, list) -> asset(principal, IDENTITY).put("roles", String.join("; ", list)));
        ParseResult result = new ParseResult();
        assets.forEach((key, meta) -> result.addAsset(new ParsedAsset(key.identifier(), key.type(), meta)));
        links.forEach(l -> result.addLink(l.from(), l.to(), l.type()));
        return result;
    }
}
